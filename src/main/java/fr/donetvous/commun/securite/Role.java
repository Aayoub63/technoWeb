package fr.donetvous.commun.securite;

/** Un compte possède un seul rôle : un administrateur n'est pas un membre. */
public enum Role {
    MEMBRE("Membre"),
    ADMIN("Administrateur");

    private final String libelle;

    Role(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }

    /** Nom de l'autorité Spring Security correspondante (ROLE_MEMBRE ou ROLE_ADMIN). */
    public String autorite() {
        return "ROLE_" + name();
    }
}
