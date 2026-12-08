package fr.donetvous.commun.securite;

/**
 * Personne à l'origine d'une requête. Les services reçoivent l'acteur en paramètre :
 * ils ne lisent jamais le contexte de sécurité eux-mêmes, et ne font jamais confiance
 * à un identifiant d'utilisateur envoyé par le client.
 */
public record Acteur(Long id, Role role) {

    public static final Acteur ANONYME = new Acteur(null, null);

    public boolean estAnonyme() {
        return id == null;
    }

    /** Vrai pour un membre (un administrateur n'en est pas un). */
    public boolean estMembre() {
        return role == Role.MEMBRE;
    }

    public boolean estAdmin() {
        return role == Role.ADMIN;
    }

    public boolean est(Long utilisateurId) {
        return id != null && id.equals(utilisateurId);
    }
}
