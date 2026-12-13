package fr.donetvous.annonce.domaine;

/**
 * Cycle de vie de l'annonce : DISPONIBLE, puis RESERVEE pour un bénéficiaire identifié
 * (retour possible à DISPONIBLE), puis DONNEE. RETIREE est la suppression logique.
 */
public enum Disponibilite {
    DISPONIBLE("Disponible"),
    RESERVEE("Réservée"),
    DONNEE("Donnée"),
    RETIREE("Retirée");

    private final String libelle;

    Disponibilite(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }

    /** Vrai tant que l'annonce peut encore être donnée (disponible ou réservée). */
    public boolean estEnCours() {
        return this == DISPONIBLE || this == RESERVEE;
    }
}
