package fr.donetvous.compte.application;

import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Component;

/**
 * Fermeture des sessions d'un utilisateur. Spring Session JDBC indexe chaque session par le
 * nom du principal (l'email, qui ne change jamais), ce qui permet de les retrouver toutes,
 * quelle que soit l'instance qui les a créées.
 */
@Component
public class SessionsUtilisateur {

    private final FindByIndexNameSessionRepository<? extends Session> sessions;

    public SessionsUtilisateur(FindByIndexNameSessionRepository<? extends Session> sessions) {
        this.sessions = sessions;
    }

    /** Supprime toutes les sessions ouvertes par cet utilisateur, sur toutes les instances. */
    public void fermerToutes(String email) {
        sessions.findByPrincipalName(email).keySet().forEach(sessions::deleteById);
    }
}
