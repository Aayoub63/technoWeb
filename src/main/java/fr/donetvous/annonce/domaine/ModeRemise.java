package fr.donetvous.annonce.domaine;

/** « Envoi possible » inclut la remise en main propre. */
public enum ModeRemise {
    MAIN_PROPRE("En main propre"),
    ENVOI_POSSIBLE("Envoi possible");

    private final String libelle;

    ModeRemise(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }
}
