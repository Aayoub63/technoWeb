package fr.donetvous.commun.securite;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;

/**
 * Limite les inscriptions par adresse IP : 10 tentatives par fenêtre de 15 minutes.
 * <p>
 * L'inscription signale un email déjà utilisé (409), par souci de clarté pour l'utilisateur. Sans cette
 * limite, ce message permettrait de tester rapidement une longue liste d'emails pour savoir lesquels ont
 * un compte. La correction complète passe par une confirmation par email, que le projet n'a pas.
 * Toute tentative compte, réussie ou non : c'est la réponse elle-même qui renseigne.
 */
@Component
public class LimiteurInscriptions {

    static final int TENTATIVES_PAR_FENETRE = 10;

    private final CompteurTentatives compteur;

    public LimiteurInscriptions(TentativeConnexionRepository tentatives, Clock horloge) {
        this.compteur = new CompteurTentatives(tentatives, horloge);
    }

    /** Durée restante avant qu'une nouvelle inscription soit acceptée depuis cette adresse, si la limite est atteinte. */
    public Optional<Duration> attente(String ip) {
        return compteur.attente(Map.of(cle(ip), TENTATIVES_PAR_FENETRE));
    }

    public void tentative(String ip) {
        compteur.compter(List.of(cle(ip)));
    }

    private static String cle(String ip) {
        return "inscription-ip:" + ip;
    }
}
