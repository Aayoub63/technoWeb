package fr.donetvous.commun.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.support.Jeu;
import fr.donetvous.support.Jeu.Personne;
import fr.donetvous.support.TestIntegration;

class LimiteConnexionsTest extends TestIntegration {

    @Autowired
    private TentativeConnexionRepository tentatives;

    @Test
    void cinq_echecs_depuis_une_adresse_bloquent_ce_compte_depuis_cette_adresse_seulement() throws Exception {
        Personne membre = jeu.membre();
        String attaquant = ipUnique();

        for (int i = 0; i < 5; i++) {
            connexion(membre.email(), "mauvais-mot-de-passe", attaquant, MediaTypes.HAL_JSON).andExpect(status().isUnauthorized());
        }
        // Même le bon mot de passe est refusé : il n'est plus vérifié.
        connexion(membre.email(), Jeu.MOT_DE_PASSE, attaquant, MediaTypes.HAL_JSON)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.status").value(429));
        connexion(membre.email(), Jeu.MOT_DE_PASSE, attaquant, MediaType.TEXT_HTML)
                .andExpect(status().isSeeOther())
                .andExpect(header().string(HttpHeaders.LOCATION, "/connexion?bloque"));
        // Le titulaire, depuis son adresse habituelle, n'est pas bloqué.
        connexion(membre.email(), Jeu.MOT_DE_PASSE, ipUnique(), MediaTypes.HAL_JSON).andExpect(status().isNoContent());
    }

    @Test
    void une_connexion_reussie_remet_a_zero_les_echecs_du_compte_depuis_cette_adresse() throws Exception {
        Personne membre = jeu.membre();
        String ip = ipUnique();

        for (int i = 0; i < 4; i++) {
            connexion(membre.email(), "faux", ip, MediaTypes.HAL_JSON).andExpect(status().isUnauthorized());
        }
        connexion(membre.email(), Jeu.MOT_DE_PASSE, ip, MediaTypes.HAL_JSON).andExpect(status().isNoContent());
        for (int i = 0; i < 4; i++) {
            connexion(membre.email(), "faux", ip, MediaTypes.HAL_JSON).andExpect(status().isUnauthorized());
        }
        connexion(membre.email(), Jeu.MOT_DE_PASSE, ip, MediaTypes.HAL_JSON).andExpect(status().isNoContent());
    }

    @Test
    void une_adresse_qui_essaie_beaucoup_de_comptes_est_bloquee() throws Exception {
        String ip = ipUnique();
        for (int i = 0; i < 30; i++) {
            connexion("inconnu-" + i + "@test.fr", "faux", ip, MediaTypes.HAL_JSON).andExpect(status().isUnauthorized());
        }
        connexion(jeu.membre().email(), Jeu.MOT_DE_PASSE, ip, MediaTypes.HAL_JSON).andExpect(status().isTooManyRequests());
    }

    @Test
    void le_blocage_cesse_avec_la_fenetre() {
        Instant debut = Instant.parse("2026-01-01T10:00:00Z");
        String email = "fenetre-" + UUID.randomUUID() + "@test.fr";
        String ip = ipUnique();

        new LimiteurConnexions(tentatives, horloge(debut)).echec(email, ip);
        for (int i = 0; i < 4; i++) {
            new LimiteurConnexions(tentatives, horloge(debut.plusSeconds(60))).echec(email, ip);
        }
        assertThat(new LimiteurConnexions(tentatives, horloge(debut.plusSeconds(120))).attente(email, ip))
                .hasValueSatisfying(reste -> assertThat(reste).isEqualTo(Duration.ofMinutes(13)));
        assertThat(new LimiteurConnexions(tentatives, horloge(debut.plus(Duration.ofMinutes(16)))).attente(email, ip)).isEmpty();
        // Après la fenêtre, le compteur repart de un : un seul échec ne bloque pas.
        new LimiteurConnexions(tentatives, horloge(debut.plus(Duration.ofMinutes(16)))).echec(email, ip);
        assertThat(new LimiteurConnexions(tentatives, horloge(debut.plus(Duration.ofMinutes(17)))).attente(email, ip)).isEmpty();
    }

    /** Plusieurs tours, chacun sur une clé neuve : la création simultanée de la ligne est la situation à risque. */
    @Test
    void des_echecs_simultanes_sont_tous_comptes() throws Exception {
        LimiteurConnexions limiteur = new LimiteurConnexions(tentatives, Clock.systemUTC());
        for (int tour = 0; tour < 20; tour++) {
            String email = "simultane-" + UUID.randomUUID() + "@test.fr";
            String ip = ipUnique();
            ExecutorService taches = Executors.newFixedThreadPool(8);
            for (int i = 0; i < 40; i++) {
                taches.submit(() -> limiteur.echec(email, ip));
            }
            taches.shutdown();
            assertThat(taches.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

            assertThat(tentatives.findByCleIn(List.of("ip:" + ip)))
                    .singleElement().satisfies(t -> assertThat(t.getEchecs()).isEqualTo(40));
        }
    }

    @Test
    void apres_connexion_le_visiteur_revient_a_l_annonce_d_origine_et_seulement_la() throws Exception {
        Personne membre = jeu.membre();
        Annonce annonce = jeu.annonce(jeu.membre(), "63");
        String origine = "/annonces/" + annonce.getId();

        connexion(membre.email(), Jeu.MOT_DE_PASSE, ipUnique(), MediaType.TEXT_HTML, origine)
                .andExpect(status().isSeeOther())
                .andExpect(header().string(HttpHeaders.LOCATION, origine));
        connexion(membre.email(), Jeu.MOT_DE_PASSE, ipUnique(), MediaType.TEXT_HTML, "https://exemple.org/piege")
                .andExpect(header().string(HttpHeaders.LOCATION, endsWith("/")));
        connexion(membre.email(), Jeu.MOT_DE_PASSE, ipUnique(), MediaType.TEXT_HTML, "//exemple.org/annonces/1")
                .andExpect(header().string(HttpHeaders.LOCATION, endsWith("/")));
        // Après un échec, le formulaire garde la destination.
        connexion(membre.email(), "faux", ipUnique(), MediaType.TEXT_HTML, origine)
                .andExpect(header().string(HttpHeaders.LOCATION, "/connexion?erreur&retour=" + origine));
    }

    @Test
    void les_erreurs_de_securite_sont_du_problem_json_valide() throws Exception {
        mvc.perform(get("/moi").accept(MediaTypes.HAL_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PROBLEM_JSON_VALUE + ";charset=UTF-8"))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.detail").value("Authentification requise."));
    }

    private ResultActions connexion(String email, String motDePasse, String ip, MediaType accept) throws Exception {
        return connexion(email, motDePasse, ip, accept, null);
    }

    private ResultActions connexion(String email, String motDePasse, String ip, MediaType accept, String retour) throws Exception {
        var requete = post("/connexion").with(csrf()).accept(accept)
                .param("email", email).param("motDePasse", motDePasse)
                .with(r -> {
                    r.setRemoteAddr(ip);
                    return r;
                });
        if (retour != null) {
            requete.param("retour", retour);
        }
        return mvc.perform(requete);
    }

    private static Clock horloge(Instant instant) {
        return Clock.fixed(instant, ZoneOffset.UTC);
    }

    private static String ipUnique() {
        UUID uuid = UUID.randomUUID();
        return "10." + (uuid.hashCode() & 0xff) + "." + ((uuid.hashCode() >> 8) & 0xff) + "." + ((uuid.hashCode() >> 16) & 0xff);
    }
}
