package fr.donetvous;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;

import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.messagerie.application.ConversationService;
import fr.donetvous.support.Jeu.Personne;
import fr.donetvous.support.TestIntegration;

/**
 * Une saisie trop longue doit donner une erreur de validation lisible, jamais une erreur 500
 * ni un « conflit » venu de la base de données.
 */
class LimitesDeSaisieTest extends TestIntegration {

    @Autowired
    private ConversationService conversations;

    @Test
    void un_mot_de_passe_de_plus_de_72_octets_est_refuse_en_422() throws Exception {
        mvc.perform(post("/inscription").with(csrf()).accept(MediaTypes.HAL_JSON).contentType(MediaType.APPLICATION_JSON)
                        .content(inscription("a".repeat(73))))
                .andExpect(status().isUnprocessableContent());
        // 60 caractères accentués : la limite en caractères passe, pas celle en octets.
        mvc.perform(post("/inscription").with(csrf()).accept(MediaTypes.HAL_JSON).contentType(MediaType.APPLICATION_JSON)
                        .content(inscription("é".repeat(60))))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(post("/inscription").with(csrf()).accept(MediaTypes.HAL_JSON).contentType(MediaType.APPLICATION_JSON)
                        .content(inscription("a".repeat(72))))
                .andExpect(status().isCreated());
    }

    @Test
    void le_formulaire_d_inscription_affiche_l_erreur_de_longueur() throws Exception {
        mvc.perform(post("/inscription").with(csrf()).accept(MediaType.TEXT_HTML)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("email", "html-" + UUID.randomUUID() + "@test.fr").param("nomAffiche", "Testeur")
                        .param("motDePasse", "é".repeat(60)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Mot de passe trop long")));
    }

    @Test
    void un_nom_de_recherche_trop_long_donne_un_message_et_non_un_conflit() throws Exception {
        mvc.perform(post("/moi/recherches").with(user(jeu.membre().principal())).with(csrf()).accept(MediaType.TEXT_HTML)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("nom", "n".repeat(120)).param("q", "velo"))
                .andExpect(status().isSeeOther())
                .andExpect(flash().attribute("erreur", containsString("entre 1 et 80 caractères")));
    }

    @Test
    void un_message_trop_long_envoye_par_formulaire_est_refuse_avec_un_message() throws Exception {
        Personne donneur = jeu.membre();
        Personne demandeur = jeu.membre();
        Annonce annonce = jeu.annonce(donneur, "63");
        Long conversation = conversations.contacterPourAnnonce(demandeur.acteur(), annonce.getId(), "Bonjour").conversation().getId();

        mvc.perform(post("/conversations/{id}/messages", conversation).with(user(demandeur.principal())).with(csrf())
                        .accept(MediaType.TEXT_HTML).contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("message", "m".repeat(2001)))
                .andExpect(status().isSeeOther())
                .andExpect(flash().attribute("erreur", containsString("2000 caractères")));
    }

    @Test
    void une_valeur_de_filtre_inconnue_ne_revele_pas_les_classes_java() throws Exception {
        mvc.perform(get("/annonces").param("etat", "INCONNU").accept(MediaTypes.HAL_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(not(containsString("fr.donetvous"))))
                .andExpect(content().string(not(containsString("java.lang"))));
    }

    private static String inscription(String motDePasse) {
        return """
                {"email":"api-%s@test.fr","nomAffiche":"Testeur","motDePasse":"%s"}""".formatted(UUID.randomUUID(), motDePasse);
    }
}
