package fr.donetvous.commun.securite;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Limite les tentatives de connexion pour freiner la recherche de mots de passe par force brute.
 * Les compteurs sont en base, donc communs à toutes les instances.
 * <p>
 * Trois compteurs sur une fenêtre fixe de 15 minutes :
 * <ul>
 * <li>compte + adresse IP : 5 échecs. Un attaquant ne bloque pas le vrai titulaire, qui se connecte depuis ailleurs ;</li>
 * <li>adresse IP : 30 échecs, quel que soit le compte visé ;</li>
 * <li>compte, toutes adresses confondues : 50 échecs, contre une attaque répartie sur de nombreuses adresses.</li>
 * </ul>
 * Un blocage n'est jamais définitif : il cesse avec la fenêtre.
 */
@Component
public class LimiteurConnexions {

    private static final int LONGUEUR_MAXIMALE_EMAIL = 254;

    private final CompteurTentatives compteur;

    public LimiteurConnexions(TentativeConnexionRepository tentatives, Clock horloge) {
        this.compteur = new CompteurTentatives(tentatives, horloge);
    }

    /** Durée restante avant qu'une nouvelle tentative soit acceptée, si l'un des compteurs est au maximum. */
    public Optional<Duration> attente(String email, String ip) {
        return compteur.attente(seuils(email, ip));
    }

    public void echec(String email, String ip) {
        compteur.compter(seuils(email, ip).keySet());
    }

    /** Une connexion réussie efface les échecs de ce compte depuis cette adresse, pas ceux de l'adresse elle-même. */
    public void succes(String email, String ip) {
        compteur.oublier(List.of(cleCompteEtIp(email, ip)));
    }

    /** Purge toutes les fenêtres expirées, y compris celles des inscriptions (même table). */
    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1H")
    public void purgerLesFenetresExpirees() {
        compteur.purgerLesFenetresExpirees();
    }

    private static Map<String, Integer> seuils(String email, String ip) {
        return Map.of(cleCompteEtIp(email, ip), 5, "ip:" + ip, 30, "compte:" + normaliser(email), 50);
    }

    private static String cleCompteEtIp(String email, String ip) {
        return "compte-ip:" + normaliser(email) + "|" + ip;
    }

    private static String normaliser(String email) {
        String normalise = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        return normalise.length() > LONGUEUR_MAXIMALE_EMAIL ? normalise.substring(0, LONGUEUR_MAXIMALE_EMAIL) : normalise;
    }
}
