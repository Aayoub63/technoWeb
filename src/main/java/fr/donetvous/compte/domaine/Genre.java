package fr.donetvous.compte.domaine;

/** Genre déclaré par le membre, facultatif. Il ne sert qu'à choisir l'avatar qu'il voit dans le bandeau. */
public enum Genre {
    FEMME("Femme"),
    HOMME("Homme");

    private final String libelle;

    Genre(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }
}
