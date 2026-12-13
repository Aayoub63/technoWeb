package fr.donetvous.annonce.application;

import java.time.Clock;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.AnnoncePubliee;
import fr.donetvous.annonce.domaine.AnnonceRepository;
import fr.donetvous.annonce.domaine.ContenuAnnonce;
import fr.donetvous.annonce.domaine.Departement;
import fr.donetvous.annonce.domaine.DepartementRepository;
import fr.donetvous.annonce.domaine.Disponibilite;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.compte.application.CompteService;
import fr.donetvous.compte.domaine.Utilisateur;

/**
 * Cas d'utilisation qui modifient les annonces. Les lectures sont dans {@link ConsultationAnnonces}.
 */
@Service
@Transactional
public class AnnonceService {

    private final AnnonceRepository annonces;
    private final DepartementRepository departements;
    private final CompteService comptes;
    private final ApplicationEventPublisher evenements;
    private final Clock horloge;

    public AnnonceService(AnnonceRepository annonces, DepartementRepository departements, CompteService comptes,
                          ApplicationEventPublisher evenements, Clock horloge) {
        this.annonces = annonces;
        this.departements = departements;
        this.comptes = comptes;
        this.evenements = evenements;
        this.horloge = horloge;
    }

    /**
     * Publie une nouvelle annonce, puis émet l'événement {@link AnnoncePubliee}.
     * Les notifications sont créées par un écouteur synchrone, dans cette même transaction :
     * tout est enregistré, ou rien.
     *
     * @return l'annonce créée, disponible et visible
     */
    public Annonce publier(Acteur acteur, ContenuAnnonce contenu) {
        Utilisateur auteur = comptes.exiger(acteur.id());
        Departement departement = departement(contenu.departementCode());

        Annonce annonce = annonces.save(Annonce.publier(auteur, contenu, departement, horloge.instant()));
        evenements.publishEvent(new AnnoncePubliee(annonce.getId()));
        return annonce;
    }

    /**
     * Renvoie l'annonce que l'acteur veut modifier, après avoir vérifié qu'il en est l'auteur
     * (404 si elle n'est pas visible pour lui, 403 sinon).
     */
    @Transactional(readOnly = true)
    public Annonce pourModification(Acteur acteur, Long id) {
        return exigerDeLAuteur(acteur, id, null);
    }

    /**
     * Remplace le contenu d'une annonce.
     *
     * @param versionAttendue version lue par le client (champ du formulaire ou If-Match), ou null
     */
    public Annonce modifier(Acteur acteur, Long id, ContenuAnnonce contenu, Long versionAttendue) {
        Annonce annonce = exigerDeLAuteur(acteur, id, versionAttendue);
        annonce.modifier(contenu, departement(contenu.departementCode()), horloge.instant());
        return annonce;
    }

    /**
     * Retire une annonce. C'est une suppression logique : un GET renverra ensuite 410 aux autres.
     *
     * @param versionAttendue version lue par le client, ou null
     */
    public void retirer(Acteur acteur, Long id, Long versionAttendue) {
        Annonce annonce = exigerDeLAuteur(acteur, id, versionAttendue);
        annonce.retirer(horloge.instant());
    }

    /**
     * Indique que l'objet a été donné.
     *
     * @param versionAttendue version lue par le client, ou null
     */
    public Annonce marquerDonnee(Acteur acteur, Long id, Long versionAttendue) {
        Annonce annonce = exigerDeLAuteur(acteur, id, versionAttendue);
        annonce.marquerDonnee(horloge.instant());
        return annonce;
    }

    /**
     * Réserve l'annonce pour un autre membre. Appelé par le module réservation, qui vérifie
     * d'abord que ce membre a contacté le donneur.
     *
     * @param beneficiaireId membre qui recevra l'objet ; son compte doit être actif
     */
    public Annonce reserver(Acteur acteur, Long id, Long beneficiaireId) {
        Annonce annonce = exigerDeLAuteur(acteur, id, null);
        Utilisateur beneficiaire = comptes.exiger(beneficiaireId);
        if (!beneficiaire.estActif()) {
            throw new Erreurs.Conflit("Ce compte est suspendu : il ne peut pas recevoir de réservation.");
        }
        annonce.reserverPour(beneficiaire, horloge.instant());
        return annonce;
    }

    /**
     * Annule une réservation. Le donneur comme le bénéficiaire peuvent le faire ; pour les
     * autres, la réservation est privée et répond 404.
     */
    public Annonce annulerReservation(Acteur acteur, Long id) {
        Annonce annonce = exiger(id);
        boolean estDonneur = annonce.estAuteur(acteur.id());
        boolean estBeneficiaire = annonce.estBeneficiaire(acteur.id());
        if (!estDonneur && !estBeneficiaire) {
            throw new Erreurs.Introuvable("Réservation introuvable.");
        }
        annonce.annulerReservation(horloge.instant());
        return annonce;
    }

    /**
     * Masque une annonce (modération). Le contenu n'est pas modifié et le motif est visible de l'auteur.
     */
    public Annonce masquer(Long id, String motif) {
        Annonce annonce = exiger(id);
        annonce.masquer(motif, horloge.instant());
        return annonce;
    }

    /**
     * Rend de nouveau visible une annonce masquée (modération).
     */
    public Annonce reafficher(Long id) {
        Annonce annonce = exiger(id);
        annonce.reafficher(horloge.instant());
        return annonce;
    }

    // Opérations réservées au module lot, toujours appelées dans sa transaction.

    /**
     * Charge les annonces qu'un donneur veut regrouper dans un lot.
     * 404 si l'une d'elles n'existe pas, 409 si l'une appartient à quelqu'un d'autre.
     */
    public List<Annonce> annoncesDuDonneur(Long donneurId, Collection<Long> ids) {
        Set<Long> idsSansDoublon = new LinkedHashSet<>(ids);
        List<Annonce> trouvees = annonces.findByIdIn(idsSansDoublon);

        if (trouvees.size() != idsSansDoublon.size()) {
            throw new Erreurs.Introuvable("Une des annonces est introuvable.");
        }
        for (Annonce annonce : trouvees) {
            if (!annonce.estAuteur(donneurId)) {
                throw new Erreurs.Conflit("Un lot ne peut regrouper que vos propres annonces.");
            }
        }
        return trouvees;
    }

    /**
     * Annonces d'un lot, dans l'ordre de leur identifiant.
     */
    public List<Annonce> annoncesDuLot(Long lotId) {
        return annonces.findByLotIdOrderByIdAsc(lotId);
    }

    /**
     * Ajoute des annonces à un lot.
     */
    public void rattacherAuLot(Collection<Annonce> aRattacher, Long lotId) {
        for (Annonce annonce : aRattacher) {
            annonce.rattacherAuLot(lotId, horloge.instant());
        }
    }

    /**
     * Sort des annonces de leur lot : elles redeviennent individuelles.
     */
    public void detacherDuLot(Collection<Annonce> aDetacher) {
        for (Annonce annonce : aDetacher) {
            annonce.detacherDuLot(horloge.instant());
        }
    }

    /**
     * Recopie le statut du lot sur chacune de ses annonces. Le lot reste la seule source de vérité :
     * seul le module lot appelle cette méthode.
     */
    public void appliquerStatutDuLot(Long lotId, Disponibilite statut) {
        for (Annonce annonce : annoncesDuLot(lotId)) {
            annonce.appliquerStatutDuLot(lotId, statut, horloge.instant());
        }
    }

    private Annonce exiger(Long id) {
        return annonces.findById(id).orElseThrow(() -> new Erreurs.Introuvable("Annonce introuvable."));
    }

    /**
     * Renvoie l'annonce si l'acteur en est l'auteur : 404 si elle n'est pas visible pour lui,
     * 403 s'il la voit sans en être l'auteur. La version attendue est comparée à celle en base ;
     * {@code @Version} protège ensuite l'intervalle entre cette vérification et le commit.
     */
    private Annonce exigerDeLAuteur(Acteur acteur, Long id, Long versionAttendue) {
        Annonce annonce = exiger(id);

        if (!annonce.estAuteur(acteur.id())) {
            if (!annonce.estConsultablePubliquement()) {
                throw new Erreurs.Introuvable("Annonce introuvable.");
            }
            throw new Erreurs.AccesRefuse("Seul l'auteur peut agir sur cette annonce.");
        }
        if (versionAttendue != null && versionAttendue != annonce.getVersion()) {
            throw new ObjectOptimisticLockingFailureException(Annonce.class, id);
        }
        return annonce;
    }

    private Departement departement(String code) {
        return departements.findById(code)
                .orElseThrow(() -> new Erreurs.Invalide("Département inconnu : " + code));
    }
}
