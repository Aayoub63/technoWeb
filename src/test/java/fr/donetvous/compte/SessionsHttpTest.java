package fr.donetvous.compte;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import fr.donetvous.compte.application.CompteService;
import fr.donetvous.support.Jeu;
import fr.donetvous.support.Jeu.Personne;

/**
 * Tests fonctionnels sur un vrai serveur et de vraies sessions JDBC, avec le même parcours
 * qu'un client en ligne de commande : jeton CSRF, connexion, appels, déconnexion.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(Jeu.class)
class SessionsHttpTest {

    private static final Pattern JETON = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"");

    @LocalServerPort
    private int port;
    @Autowired
    private Jeu jeu;
    @Autowired
    private CompteService comptes;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void la_session_est_stockee_en_base_et_la_suspension_la_ferme() throws Exception {
        Personne alice = jeu.membre();
        Client client = new Client();
        client.connecter(alice.email());
        assertThat(client.get("/moi").statusCode()).isEqualTo(200);
        assertThat(jdbc.queryForObject("select count(*) from spring_session where principal_name = ?", Long.class, alice.email()))
                .as("session partagée entre instances : en base").isEqualTo(1L);

        comptes.suspendre(alice.id());

        assertThat(client.get("/moi").statusCode()).isEqualTo(401);
        assertThat(new Client().connecterStatut(alice.email())).as("connexion refusée").isEqualTo(401);
    }

    @Test
    void la_deconnexion_invalide_la_session() throws Exception {
        Personne bruno = jeu.membre();
        Client client = new Client();
        client.connecter(bruno.email());

        HttpResponse<String> deconnexion = client.envoyer(HttpRequest.newBuilder(client.uri("/deconnexion"))
                .header("X-CSRF-TOKEN", client.jeton()).POST(HttpRequest.BodyPublishers.noBody()));

        assertThat(deconnexion.statusCode()).isEqualTo(204);
        assertThat(client.get("/moi").statusCode()).isEqualTo(401);
    }

    @Test
    void la_connexion_change_l_identifiant_de_session_et_le_jeton() throws Exception {
        Personne chloe = jeu.membre();
        Client client = new Client();
        String jetonAvant = client.jeton();
        String sessionAvant = client.cookieSession();

        client.connecter(chloe.email());

        assertThat(client.cookieSession()).isNotEqualTo(sessionAvant);
        assertThat(client.jeton()).isNotEqualTo(jetonAvant);
    }

    /** Client HTTP minimal qui garde ses cookies, comme curl avec un fichier de cookies. */
    private final class Client {

        private final CookieManager cookies = new CookieManager();
        private final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();

        URI uri(String chemin) {
            return URI.create("http://localhost:" + port + chemin);
        }

        String jeton() throws IOException, InterruptedException {
            Matcher m = JETON.matcher(get("/csrf").body());
            assertThat(m.find()).isTrue();
            return m.group(1);
        }

        String cookieSession() {
            return cookies.getCookieStore().getCookies().stream().filter(c -> c.getName().equals("SESSION"))
                    .map(HttpCookie::getValue).findFirst().orElse(null);
        }

        void connecter(String email) throws IOException, InterruptedException {
            assertThat(connecterStatut(email)).isEqualTo(204);
        }

        int connecterStatut(String email) throws IOException, InterruptedException {
            String formulaire = "email=" + email + "&motDePasse=" + Jeu.MOT_DE_PASSE;
            return envoyer(HttpRequest.newBuilder(uri("/connexion"))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .header("X-CSRF-TOKEN", jeton())
                    .POST(HttpRequest.BodyPublishers.ofString(formulaire))).statusCode();
        }

        HttpResponse<String> get(String chemin) throws IOException, InterruptedException {
            return envoyer(HttpRequest.newBuilder(uri(chemin)).GET());
        }

        HttpResponse<String> envoyer(HttpRequest.Builder requete) throws IOException, InterruptedException {
            return http.send(requete.header("Accept", "application/hal+json, application/json").build(),
                    HttpResponse.BodyHandlers.ofString());
        }
    }
}
