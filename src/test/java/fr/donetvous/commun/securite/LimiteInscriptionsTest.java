package fr.donetvous.commun.securite;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import fr.donetvous.support.TestIntegration;

/** Un email ne sert qu'à un seul compte, et l'inscription est limitée par adresse IP. */
class LimiteInscriptionsTest extends TestIntegration {

    @Test
    void un_email_deja_utilise_est_refuse_meme_avec_une_autre_casse() throws Exception {
        String email = "doublon-" + UUID.randomUUID() + "@test.fr";

        inscriptionApi(email, ipUnique()).andExpect(status().isCreated());
        inscriptionApi(email, ipUnique())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Un compte existe déjà avec cet email."));
        inscriptionApi(email.toUpperCase(), ipUnique()).andExpect(status().isConflict());
        // Par le formulaire, le même refus est affiché sur la page, sans créer de compte.
        inscriptionHtml(email.toUpperCase(), ipUnique())
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Un compte existe déjà avec cet email.")));
    }

    @Test
    void au_dela_de_la_limite_une_adresse_ne_peut_plus_s_inscrire_mais_les_autres_si() throws Exception {
        String ip = ipUnique();
        for (int i = 0; i < LimiteurInscriptions.TENTATIVES_PAR_FENETRE; i++) {
            inscriptionApi(emailUnique(), ip).andExpect(status().isCreated());
        }

        inscriptionApi(emailUnique(), ip)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.status").value(429));
        inscriptionHtml(emailUnique(), ip)
                .andExpect(status().isSeeOther())
                .andExpect(header().string(HttpHeaders.LOCATION, "/inscription?bloque"));
        mvc.perform(get("/inscription?bloque").accept(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("inscriptions depuis votre connexion")));
        // Une autre adresse n'est pas concernée.
        inscriptionApi(emailUnique(), ipUnique()).andExpect(status().isCreated());
    }

    @Test
    void les_refus_comptent_aussi_car_c_est_la_reponse_qui_renseigne() throws Exception {
        String ip = ipUnique();
        String email = emailUnique();
        inscriptionApi(email, ip).andExpect(status().isCreated());
        for (int i = 1; i < LimiteurInscriptions.TENTATIVES_PAR_FENETRE; i++) {
            inscriptionApi(email, ip).andExpect(status().isConflict());
        }
        inscriptionApi(email, ip).andExpect(status().isTooManyRequests());
    }

    private ResultActions inscriptionApi(String email, String ip) throws Exception {
        return mvc.perform(post("/inscription").with(csrf()).accept(MediaTypes.HAL_JSON)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","nomAffiche":"Testeur","motDePasse":"un-mot-de-passe-solide"}""".formatted(email))
                .with(r -> {
                    r.setRemoteAddr(ip);
                    return r;
                }));
    }

    private ResultActions inscriptionHtml(String email, String ip) throws Exception {
        return mvc.perform(post("/inscription").with(csrf()).accept(MediaType.TEXT_HTML)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("email", email).param("nomAffiche", "Testeur").param("motDePasse", "un-mot-de-passe-solide")
                .with(r -> {
                    r.setRemoteAddr(ip);
                    return r;
                }));
    }

    private static String emailUnique() {
        return "limite-" + UUID.randomUUID() + "@test.fr";
    }

    private static String ipUnique() {
        UUID uuid = UUID.randomUUID();
        return "10." + (uuid.hashCode() & 0xff) + "." + ((uuid.hashCode() >> 8) & 0xff) + "." + ((uuid.hashCode() >> 16) & 0xff);
    }
}
