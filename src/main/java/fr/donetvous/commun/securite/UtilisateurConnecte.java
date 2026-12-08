package fr.donetvous.commun.securite;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;

import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Principal stocké dans la session (donc sérialisé en base par Spring Session).
 * Le hash du mot de passe est effacé après l'authentification.
 */
public final class UtilisateurConnecte implements UserDetails, CredentialsContainer, Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Long id;
    private final String email;
    private final String nomAffiche;
    private final Role role;
    private final boolean actif;
    private String motDePasseHash;

    public UtilisateurConnecte(Long id, String email, String nomAffiche, Role role, boolean actif, String motDePasseHash) {
        this.id = id;
        this.email = email;
        this.nomAffiche = nomAffiche;
        this.role = role;
        this.actif = actif;
        this.motDePasseHash = motDePasseHash;
    }

    /** Acteur transmis aux services. */
    public Acteur acteur() {
        return new Acteur(id, role);
    }

    public Long getId() {
        return id;
    }

    public String getNomAffiche() {
        return nomAffiche;
    }

    public Role getRole() {
        return role;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority(role.autorite()));
    }

    @Override
    public String getPassword() {
        return motDePasseHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        return actif;
    }

    @Override
    public void eraseCredentials() {
        motDePasseHash = null;
    }
}
