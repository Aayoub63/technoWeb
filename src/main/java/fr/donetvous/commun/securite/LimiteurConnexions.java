package fr.donetvous.commun.securite;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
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

    static final Duration FENETRE = Duration.ofMinutes(15);

    private static final int LONGUEUR_MAXIMALE_EMAIL = 254;
    private static final int ESSAIS_MAXIMUM = 5;

    private final TentativeConnexionRepository tentatives;
    private final Clock horloge;

    public LimiteurConnexions(TentativeConnexionRepository tentatives, Clock horloge) {
        this.tentatives = tentatives;
        this.horloge = horloge;
    }

    /** Durée restante avant qu'une nouvelle tentative soit acceptée, si l'un des compteurs est au maximum. */
    public Optional<Duration> attente(String email, String ip) {
        Map<String, Integer> seuils = seuils(email, ip);
        Instant maintenant = horloge.instant();
        return tentatives.findByCleIn(seuils.keySet()).stream()
                .filter(t -> t.getEchecs() >= seuils.get(t.getCle()))
                .map(t -> Duration.between(maintenant, t.getDebutFenetre().plus(FENETRE)))
                .filter(reste -> reste.isPositive())
                .max(Duration::compareTo);
    }

    public void echec(String email, String ip) {
        Instant maintenant = horloge.instant();
        for (String cle : seuils(email, ip).keySet()) {
            ajouterEchec(cle, maintenant);
        }
    }

    /** Une connexion réussie efface les échecs de ce compte depuis cette adresse, pas ceux de l'adresse elle-même. */
    public void succes(String email, String ip) {
        tentatives.oublier(List.of(cleCompteEtIp(email, ip)));
    }

    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1H")
    public void purgerLesFenetresExpirees() {
        tentatives.purgerAvant(horloge.instant().minus(FENETRE));
    }

    /**
     * Incrémente la ligne, ou la crée. Si une autre requête la crée au même moment, l'insertion échoue
     * et on recommence : selon la base, la ligne concurrente peut ne pas être encore validée au premier essai.
     */
    private void ajouterEchec(String cle, Instant maintenant) {
        Instant limite = maintenant.minus(FENETRE);
        for (int essai = 0; essai < ESSAIS_MAXIMUM; essai++) {
            if (tentatives.ajouterEchec(cle, maintenant, limite) > 0) {
                return;
            }
            try {
                tentatives.saveAndFlush(new TentativeConnexion(cle, maintenant));
                return;
            } catch (DataIntegrityViolationException creeeEntreTemps) {
                // La ligne existe désormais : le tour suivant l'incrémente.
            }
        }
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
