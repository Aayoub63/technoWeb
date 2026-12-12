package fr.donetvous.compte.application;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.donetvous.commun.securite.UtilisateurConnecte;
import fr.donetvous.compte.domaine.UtilisateurRepository;

/** Un compte suspendu est désactivé : Spring Security refuse alors la connexion. */
@Service
public class ChargementUtilisateur implements UserDetailsService {

    private final UtilisateurRepository utilisateurs;

    public ChargementUtilisateur(UtilisateurRepository utilisateurs) {
        this.utilisateurs = utilisateurs;
    }

    /** Charge le compte par son email ; un compte suspendu est chargé désactivé. */
    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        return utilisateurs.findByEmail(Emails.normaliser(email))
                .map(u -> new UtilisateurConnecte(u.getId(), u.getEmail(), u.getNomAffiche(), u.getRole(),
                        u.estActif(), u.getMotDePasseHash()))
                .orElseThrow(() -> new UsernameNotFoundException("Identifiants invalides."));
    }
}
