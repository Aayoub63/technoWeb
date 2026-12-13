package fr.donetvous.annonce.application;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.AnnonceRepository;
import fr.donetvous.annonce.domaine.AnnonceSpecifications;
import fr.donetvous.annonce.domaine.Categorie;
import fr.donetvous.annonce.domaine.CriteresRecherche;
import fr.donetvous.annonce.domaine.Departement;
import fr.donetvous.annonce.domaine.DepartementRepository;
import fr.donetvous.annonce.domaine.Disponibilite;
import fr.donetvous.annonce.domaine.Visibilite;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.commun.http.Paginations;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.compte.domaine.StatutCompte;

/** Cas d'utilisation en lecture seule sur les annonces. */
@Service
@Transactional(readOnly = true)
public class ConsultationAnnonces {

    private static final Set<String> TRIS_AUTORISES = Set.of("datePublication", "titre");

    private final AnnonceRepository annonces;
    private final DepartementRepository departements;
    private final AnnoncePermissions permissions;

    public ConsultationAnnonces(AnnonceRepository annonces, DepartementRepository departements, AnnoncePermissions permissions) {
        this.annonces = annonces;
        this.departements = departements;
        this.permissions = permissions;
    }

    /**
     * Recherche publique : annonces visibles d'auteurs actifs. Tri autorisé sur datePublication et titre
     * (400 sinon).
     */
    public Page<Annonce> rechercher(CriteresRecherche criteres, Pageable pageable) {
        for (Sort.Order ordre : pageable.getSort()) {
            if (!TRIS_AUTORISES.contains(ordre.getProperty())) {
                throw new Erreurs.RequeteIncorrecte("Tri non autorisé : " + ordre.getProperty());
            }
        }
        return annonces.findAll(AnnonceSpecifications.pour(criteres), pageable);
    }

    /** Les annonces disponibles les plus récentes, pour la page d'accueil. */
    public List<Annonce> dernieresDisponibles(int nombre) {
        CriteresRecherche disponibles = new CriteresRecherche(null, null, null, null, null, Set.of(), null, true);
        return annonces.findAll(AnnonceSpecifications.pour(disponibles),
                PageRequest.of(0, nombre, Sort.by(Sort.Direction.DESC, "datePublication"))).getContent();
    }

    /** Nombre d'annonces disponibles par catégorie ; chaque catégorie est présente, au besoin avec 0. */
    public Map<Categorie, Long> nombreParCategorie() {
        Map<Categorie, Long> nombres = new EnumMap<>(Categorie.class);
        for (Categorie categorie : Categorie.values()) {
            nombres.put(categorie, 0L);
        }
        for (Object[] ligne : annonces.compterParCategorie(Visibilite.VISIBLE, Disponibilite.DISPONIBLE, StatutCompte.ACTIF)) {
            nombres.put((Categorie) ligne[0], (Long) ligne[1]);
        }
        return nombres;
    }

    /** Annonces de l'acteur encore à donner (disponibles ou réservées). */
    public long nombreEnCours(Acteur acteur) {
        return annonces.countByAuteurIdAndDisponibiliteIn(acteur.id(), List.of(Disponibilite.DISPONIBLE, Disponibilite.RESERVEE));
    }

    /** Annonces individuelles réservées pour l'acteur. */
    public List<Annonce> reserveesPour(Acteur acteur) {
        return annonces.findByBeneficiaireIdAndDisponibiliteOrderByDateReservationDesc(acteur.id(), Disponibilite.RESERVEE);
    }

    /** Annonces individuelles de l'acteur réservées pour quelqu'un. */
    public List<Annonce> reserveesParLAuteur(Acteur acteur) {
        return annonces.findByAuteurIdAndDisponibiliteAndLotIdIsNullOrderByDateReservationDesc(acteur.id(), Disponibilite.RESERVEE);
    }

    /** 410 pour une annonce retirée, 404 pour une annonce que l'acteur ne peut pas voir. */
    public Annonce consulter(Acteur acteur, Long id) {
        Annonce annonce = trouver(id);
        boolean auteurOuAdmin = annonce.estAuteur(acteur.id()) || acteur.estAdmin();
        if (annonce.getDisponibilite() == Disponibilite.RETIREE && !auteurOuAdmin) {
            throw new Erreurs.Retiree("Cette annonce a été retirée par son auteur.");
        }
        if (!permissions.peutConsulter(acteur, annonce)) {
            throw new Erreurs.Introuvable("Annonce introuvable.");
        }
        return annonce;
    }

    /** Accès interne, sans contrôle de droits, pour les autres modules. */
    public Annonce trouver(Long id) {
        return annonces.findById(id).orElseThrow(() -> new Erreurs.Introuvable("Annonce introuvable."));
    }

    /** Toutes les annonces de l'acteur, y compris retirées, données ou masquées. */
    public Page<Annonce> deLAuteur(Acteur acteur, Pageable pageable) {
        return annonces.findByAuteurIdOrderByDatePublicationDesc(acteur.id(), Paginations.sansTri(pageable));
    }

    /** Annonces d'un lot, dans l'ordre de leur identifiant. */
    public List<Annonce> duLot(Long lotId) {
        return annonces.findByLotIdOrderByIdAsc(lotId);
    }

    /** Annonces de plusieurs lots, regroupées par lot, en une seule requête. */
    public Map<Long, List<Annonce>> parLot(Collection<Long> lotIds) {
        Map<Long, List<Annonce>> resultat = new HashMap<>();
        lotIds.forEach(id -> resultat.put(id, new ArrayList<>()));
        if (!lotIds.isEmpty()) {
            annonces.findByLotIdInOrderByIdAsc(lotIds).forEach(annonce -> resultat.get(annonce.getLotId()).add(annonce));
        }
        return resultat;
    }

    /** Annonces que le membre peut encore regrouper dans un lot. */
    public List<Annonce> groupables(Acteur acteur) {
        return annonces.findByAuteurIdAndDisponibiliteAndVisibiliteAndLotIdIsNullOrderByDatePublicationDesc(
                acteur.id(), Disponibilite.DISPONIBLE, Visibilite.VISIBLE);
    }

    /** Annonces pour la modération, éventuellement filtrées par visibilité. */
    public Page<Annonce> pourModeration(Visibilite visibilite, Pageable pageable) {
        return visibilite == null
                ? annonces.findAllByOrderByDatePublicationDesc(Paginations.sansTri(pageable))
                : annonces.findByVisibiliteOrderByDatePublicationDesc(visibilite, Paginations.sansTri(pageable));
    }

    public long nombreDAnnonces(Long auteurId) {
        return annonces.countByAuteurId(auteurId);
    }

    public Optional<Departement> departement(String code) {
        return departements.findById(code);
    }

    /** Tous les départements, triés par code (listes déroulantes). */
    public List<Departement> departements() {
        return departements.findAllByOrderByCodeAsc();
    }
}
