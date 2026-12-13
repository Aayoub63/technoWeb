package fr.donetvous.annonce.domaine;

import java.util.Collection;
import java.util.Collections;
import java.util.Locale;
import java.util.Set;

/**
 * Critères de recherche, partagés par la recherche d'annonces, les recherches sauvegardées
 * et la génération des notifications. Les filtres se combinent par un ET ; pour les mots-clés,
 * il suffit d'un mot-clé en commun.
 */
public record CriteresRecherche(String texte, String departementCode, Categorie categorie, Etat etat, ModeRemise modeRemise,
                                Set<String> motsCles, Long auteurId, boolean disponiblesUniquement) {

    public CriteresRecherche {
        texte = texte == null || texte.isBlank() ? null : texte.trim();
        departementCode = departementCode == null || departementCode.isBlank() ? null : departementCode.trim().toUpperCase(Locale.ROOT);
        motsCles = motsCles == null ? Set.of() : Collections.unmodifiableSet(MotsCles.normaliser(motsCles));
    }

    /** Critères vides : toutes les annonces visibles. */
    public static CriteresRecherche aucun() {
        return new CriteresRecherche(null, null, null, null, null, Set.of(), null, false);
    }

    /** Critères choisis par l'utilisateur, sans filtre sur l'auteur ni sur la disponibilité. */
    public static CriteresRecherche de(String texte, String departementCode, Categorie categorie, Etat etat,
                                       ModeRemise modeRemise, Collection<String> motsCles) {
        return new CriteresRecherche(texte, departementCode, categorie, etat, modeRemise,
                motsCles == null ? Set.of() : Set.copyOf(motsCles), null, false);
    }

    /** Une recherche sauvegardée sans aucun critère correspondrait à toutes les annonces. */
    public boolean estVide() {
        return texte == null && departementCode == null && categorie == null && etat == null && modeRemise == null && motsCles.isEmpty();
    }

    /**
     * Version en mémoire des critères de {@code AnnonceSpecifications}, utilisée pour les
     * notifications. Elle ne vérifie que les critères choisis par l'utilisateur : visibilité,
     * disponibilité et statut de l'auteur sont filtrés en amont. Un test compare les deux.
     */
    public boolean correspond(Annonce annonce) {
        if (departementCode != null && !departementCode.equals(annonce.codeDepartement())) {
            return false;
        }
        if (categorie != null && categorie != annonce.getCategorie()) {
            return false;
        }
        if (etat != null && etat != annonce.getEtat()) {
            return false;
        }
        if (modeRemise != null && modeRemise != annonce.getModeRemise()) {
            return false;
        }
        if (auteurId != null && !annonce.estAuteur(auteurId)) {
            return false;
        }
        if (!motsCles.isEmpty() && Collections.disjoint(motsCles, annonce.getMotsCles())) {
            return false;
        }
        if (texte != null) {
            String cherche = texte.toLowerCase(Locale.ROOT);
            return annonce.getTitre().toLowerCase(Locale.ROOT).contains(cherche)
                    || annonce.getDescription().toLowerCase(Locale.ROOT).contains(cherche);
        }
        return true;
    }
}
