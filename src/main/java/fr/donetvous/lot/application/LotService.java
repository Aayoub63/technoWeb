package fr.donetvous.lot.application;

import java.time.Clock;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.donetvous.annonce.application.AnnonceService;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.compte.application.CompteService;
import fr.donetvous.compte.domaine.Utilisateur;
import fr.donetvous.lot.domaine.Lot;
import fr.donetvous.lot.domaine.LotRepository;

/**
 * Cas d'utilisation qui modifient un lot. Chaque opération touche le lot et ses annonces
 * dans une seule transaction : si une annonce a changé entre-temps (@Version), tout est
 * annulé. Un lot n'est donc jamais donné ou réservé en partie.
 */
@Service
@Transactional
public class LotService {

    private final LotRepository lots;
    private final AnnonceService annonces;
    private final CompteService comptes;
    private final ConsultationLots consultation;
    private final Clock horloge;

    public LotService(LotRepository lots, AnnonceService annonces, CompteService comptes,
                      ConsultationLots consultation, Clock horloge) {
        this.lots = lots;
        this.annonces = annonces;
        this.comptes = comptes;
        this.consultation = consultation;
        this.horloge = horloge;
    }

    /** Crée un lot d'au moins deux annonces du même donneur (422 sinon, 409 si une annonce ne convient pas). */
    public Lot creer(Acteur acteur, String titre, Collection<Long> annonceIds) {
        Set<Long> ids = new LinkedHashSet<>(annonceIds);
        if (ids.size() < Lot.TAILLE_MINIMALE) {
            throw new Erreurs.Invalide("Un lot regroupe au moins " + Lot.TAILLE_MINIMALE + " annonces.");
        }
        List<Annonce> aRegrouper = annonces.annoncesDuDonneur(acteur.id(), ids);
        Lot lot = lots.saveAndFlush(Lot.creer(comptes.exiger(acteur.id()), titre, horloge.instant()));
        annonces.rattacherAuLot(aRegrouper, lot.getId());
        return lot;
    }

    public Lot renommer(Acteur acteur, Long id, String titre, Long versionAttendue) {
        Lot lot = chargerPourEcriture(acteur, id, versionAttendue);
        lot.renommer(titre, horloge.instant());
        return lot;
    }

    /** Ajoute une annonce au lot ; sans effet si elle y est déjà. */
    public void ajouterAnnonce(Acteur acteur, Long id, Long annonceId) {
        Lot lot = chargerPourEcriture(acteur, id, null);
        lot.exigerComposable();
        List<Annonce> aAjouter = annonces.annoncesDuDonneur(acteur.id(), List.of(annonceId));
        if (!Objects.equals(aAjouter.getFirst().getLotId(), id)) {
            annonces.rattacherAuLot(aAjouter, id);
        }
    }

    /** Sort une annonce du lot ; refusé s'il ne restait que deux annonces (409 : il faut dissoudre). */
    public void retirerAnnonce(Acteur acteur, Long id, Long annonceId) {
        Lot lot = chargerPourEcriture(acteur, id, null);
        lot.exigerComposable();
        List<Annonce> contenu = annonces.annoncesDuLot(id);
        Annonce cible = contenu.stream().filter(a -> a.getId().equals(annonceId)).findFirst()
                .orElseThrow(() -> new Erreurs.Introuvable("Cette annonce ne fait pas partie du lot."));
        if (contenu.size() <= Lot.TAILLE_MINIMALE) {
            throw new Erreurs.Conflit("Un lot doit garder au moins " + Lot.TAILLE_MINIMALE
                    + " annonces : dissolvez-le pour libérer toutes ses annonces.");
        }
        annonces.detacherDuLot(List.of(cible));
    }

    /** Le lot passe à DISSOUS avec un instantané de sa composition ; ses annonces redeviennent individuelles. */
    public void dissoudre(Acteur acteur, Long id, Long versionAttendue) {
        Lot lot = chargerPourEcriture(acteur, id, versionAttendue);
        List<Annonce> contenu = annonces.annoncesDuLot(id);
        lot.dissoudre(contenu, horloge.instant());
        annonces.detacherDuLot(contenu);
    }

    /** Marque le lot comme donné, avec toutes ses annonces, dans une seule transaction. */
    public Lot marquerDonne(Acteur acteur, Long id, Long versionAttendue) {
        Lot lot = chargerPourEcriture(acteur, id, versionAttendue);
        lot.marquerDonne(horloge.instant());
        annonces.appliquerStatutDuLot(id, lot.getStatut().statutDesAnnonces());
        return lot;
    }

    /** Appelé par le module réservation, qui vérifie d'abord que le bénéficiaire a pris contact. */
    public Lot reserver(Acteur acteur, Long id, Long beneficiaireId) {
        Lot lot = chargerPourEcriture(acteur, id, null);
        Utilisateur beneficiaire = comptes.exiger(beneficiaireId);
        if (!beneficiaire.estActif()) {
            throw new Erreurs.Conflit("Ce compte est suspendu : il ne peut pas recevoir de réservation.");
        }
        lot.reserverPour(beneficiaire, horloge.instant());
        annonces.appliquerStatutDuLot(id, lot.getStatut().statutDesAnnonces());
        return lot;
    }

    /** Annule la réservation du lot (donneur ou bénéficiaire) ; ses annonces redeviennent disponibles. */
    public Lot annulerReservation(Acteur acteur, Long id) {
        Lot lot = lots.findPourModification(id).orElseThrow(() -> new Erreurs.Introuvable("Lot introuvable."));
        if (!lot.estDonneur(acteur.id()) && !lot.estBeneficiaire(acteur.id())) {
            throw new Erreurs.Introuvable("Réservation introuvable.");
        }
        lot.annulerReservation(horloge.instant());
        annonces.appliquerStatutDuLot(id, lot.getStatut().statutDesAnnonces());
        return lot;
    }

    /** Vérifie que l'acteur est le donneur (404 / 403) et renvoie le lot, avant une modification. */
    @Transactional(readOnly = true)
    public Lot verifierDonneur(Acteur acteur, Long id) {
        return exigerDonneur(acteur, lots.findById(id).orElseThrow(() -> new Erreurs.Introuvable("Lot introuvable.")));
    }

    private Lot chargerPourEcriture(Acteur acteur, Long id, Long versionAttendue) {
        Lot lot = exigerDonneur(acteur, lots.findPourModification(id)
                .orElseThrow(() -> new Erreurs.Introuvable("Lot introuvable.")));
        if (versionAttendue != null && versionAttendue != lot.getVersion()) {
            throw new ObjectOptimisticLockingFailureException(Lot.class, id);
        }
        return lot;
    }

    private Lot exigerDonneur(Acteur acteur, Lot lot) {
        if (!lot.estDonneur(acteur.id())) {
            if (!consultation.estVisible(acteur, lot)) {
                throw new Erreurs.Introuvable("Lot introuvable.");
            }
            throw new Erreurs.AccesRefuse("Seul le donneur peut modifier ce lot.");
        }
        return lot;
    }
}
