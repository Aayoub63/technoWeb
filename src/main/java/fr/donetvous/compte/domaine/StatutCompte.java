package fr.donetvous.compte.domaine;

public enum StatutCompte {
    ACTIF("Actif"),
    SUSPENDU("Suspendu");

    private final String libelle;

    StatutCompte(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }
}
