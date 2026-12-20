package fr.donetvous.commun.securite;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;

/**
 * Compteurs de tentatives sur une fenêtre fixe, stockés en base et donc communs à toutes les instances.
 * Partagé par la limite des connexions et celle des inscriptions ; chacune choisit ses clés et ses seuils.
 */
class CompteurTentatives {

    static final Duration FENETRE = Duration.ofMinutes(15);

    private static final int ESSAIS_MAXIMUM = 5;

    private final TentativeConnexionRepository tentatives;
    private final Clock horloge;

    CompteurTentatives(TentativeConnexionRepository tentatives, Clock horloge) {
        this.tentatives = tentatives;
        this.horloge = horloge;
    }

    /** Durée restante avant qu'une nouvelle tentative soit acceptée, si l'une des clés a atteint son seuil. */
    Optional<Duration> attente(Map<String, Integer> seuils) {
        Instant maintenant = horloge.instant();
        return tentatives.findByCleIn(seuils.keySet()).stream()
                .filter(t -> t.getEchecs() >= seuils.get(t.getCle()))
                .map(t -> Duration.between(maintenant, t.getDebutFenetre().plus(FENETRE)))
                .filter(reste -> reste.isPositive())
                .max(Duration::compareTo);
    }

    void compter(Collection<String> cles) {
        Instant maintenant = horloge.instant();
        for (String cle : cles) {
            compter(cle, maintenant);
        }
    }

    void oublier(Collection<String> cles) {
        tentatives.oublier(cles);
    }

    void purgerLesFenetresExpirees() {
        tentatives.purgerAvant(horloge.instant().minus(FENETRE));
    }

    /**
     * Incrémente la ligne, ou la crée. Si une autre requête la crée au même moment, l'insertion échoue
     * et on recommence : selon la base, la ligne concurrente peut ne pas être encore validée au premier essai.
     */
    private void compter(String cle, Instant maintenant) {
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
}
