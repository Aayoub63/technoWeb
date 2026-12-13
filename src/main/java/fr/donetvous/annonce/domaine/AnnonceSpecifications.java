package fr.donetvous.annonce.domaine;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

import org.springframework.data.jpa.domain.Specification;

import fr.donetvous.compte.domaine.StatutCompte;

/**
 * Recherche dynamique : un prédicat par critère renseigné. Le filtre sur les mots-clés passe
 * par une sous-requête EXISTS, ce qui évite les doublons et garde une pagination exacte.
 */
public final class AnnonceSpecifications {

    private static final char ECHAPPEMENT = '\\';

    private AnnonceSpecifications() {
    }

    /** Construit la requête de recherche correspondant aux critères donnés. */
    public static Specification<Annonce> pour(CriteresRecherche criteres) {
        return (racine, requete, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            conditions.add(cb.equal(racine.get("visibilite"), Visibilite.VISIBLE));
            conditions.add(cb.equal(racine.get("auteur").get("statut"), StatutCompte.ACTIF));
            conditions.add(criteres.disponiblesUniquement()
                    ? cb.equal(racine.get("disponibilite"), Disponibilite.DISPONIBLE)
                    : racine.get("disponibilite").in(Disponibilite.DISPONIBLE, Disponibilite.RESERVEE));

            if (criteres.texte() != null) {
                String motif = "%" + echapper(criteres.texte().toLowerCase(Locale.ROOT)) + "%";
                conditions.add(cb.or(
                        cb.like(cb.lower(racine.get("titre")), motif, ECHAPPEMENT),
                        cb.like(cb.lower(racine.get("description")), motif, ECHAPPEMENT)));
            }
            if (criteres.departementCode() != null) {
                conditions.add(cb.equal(racine.get("departement").get("code"), criteres.departementCode()));
            }
            if (criteres.categorie() != null) {
                conditions.add(cb.equal(racine.get("categorie"), criteres.categorie()));
            }
            if (criteres.etat() != null) {
                conditions.add(cb.equal(racine.get("etat"), criteres.etat()));
            }
            if (criteres.modeRemise() != null) {
                conditions.add(cb.equal(racine.get("modeRemise"), criteres.modeRemise()));
            }
            if (criteres.auteurId() != null) {
                conditions.add(cb.equal(racine.get("auteur").get("id"), criteres.auteurId()));
            }
            if (!criteres.motsCles().isEmpty()) {
                Subquery<Long> sousRequete = requete.subquery(Long.class);
                Root<Annonce> autre = sousRequete.from(Annonce.class);
                Join<Annonce, String> motCle = autre.join("motsCles");
                sousRequete.select(autre.get("id"))
                        .where(cb.equal(autre.get("id"), racine.get("id")), motCle.in(criteres.motsCles()));
                conditions.add(cb.exists(sousRequete));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }

    private static String echapper(String texte) {
        return texte.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
