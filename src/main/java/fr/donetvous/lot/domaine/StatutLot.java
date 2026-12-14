package fr.donetvous.lot.domaine;

import fr.donetvous.annonce.domaine.Disponibilite;

public enum StatutLot {
    DISPONIBLE("Disponible", Disponibilite.DISPONIBLE),
    RESERVE("Réservé", Disponibilite.RESERVEE),
    DONNE("Donné", Disponibilite.DONNEE),
    DISSOUS("Dissous", null);

    private final String libelle;
    private final Disponibilite statutDesAnnonces;

    StatutLot(String libelle, Disponibilite statutDesAnnonces) {
        this.libelle = libelle;
        this.statutDesAnnonces = statutDesAnnonces;
    }

    public String getLibelle() {
        return libelle;
    }

    /** Statut recopié sur chaque annonce du lot. */
    public Disponibilite statutDesAnnonces() {
        return statutDesAnnonces;
    }

    /** Vrai tant que le lot peut encore être donné (disponible ou réservé). */
    public boolean estEnCours() {
        return this == DISPONIBLE || this == RESERVE;
    }
}
