package fr.donetvous.annonce.domaine;

/** État physique de l'objet donné. */
public enum Etat {
    NEUF("Neuf"),
    TRES_BON("Très bon état"),
    BON("Bon état"),
    USAGE("Usagé"),
    POUR_PIECES("Pour pièces");

    private final String libelle;

    Etat(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }
}
