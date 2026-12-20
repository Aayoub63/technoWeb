package fr.donetvous.annonce.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.util.DigestUtils;

import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.support.Jeu.Personne;
import fr.donetvous.support.Jeu;
import fr.donetvous.support.TestIntegration;

/** Ressource /annonces : négociation de contenu, codes HTTP, cache et requêtes conditionnelles. */
class HttpAnnoncesTest extends TestIntegration {

    private static final String CORPS = """
            {"titre":"Table basse","description":"En chêne.","etat":"BON","departement":"63",
             "modeRemise":"MAIN_PROPRE","motsCles":["Meuble"]}""";

    @Test
    void la_meme_url_sert_du_html_ou_du_hal_selon_l_en_tete_accept() throws Exception {
        Annonce annonce = jeu.annonce(jeu.membre(), "63");

        mvc.perform(get("/annonces/{id}", annonce.getId()).accept(MediaType.TEXT_HTML))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString(annonce.getTitre())));
        mvc.perform(get("/annonces/{id}", annonce.getId()).accept(MediaTypes.HAL_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaTypes.HAL_JSON))
                .andExpect(jsonPath("$.titre").value(annonce.getTitre()))
                .andExpect(jsonPath("$._links.self.href").exists())
                .andExpect(jsonPath("$._links.auteur.href").exists());
    }

    @Test
    void sans_preference_le_serveur_choisit_hal_et_refuse_un_type_inconnu() throws Exception {
        Annonce annonce = jeu.annonce(jeu.membre(), "63");

        mvc.perform(get("/annonces/{id}", annonce.getId()).accept(MediaType.ALL))
                .andExpect(content().contentTypeCompatibleWith(MediaTypes.HAL_JSON));
        mvc.perform(get("/annonces/{id}", annonce.getId()).accept(MediaType.TEXT_PLAIN))
                .andExpect(status().isNotAcceptable());
    }

    @Test
    void l_etag_est_l_empreinte_exacte_des_octets_envoyes_et_permet_un_304() throws Exception {
        Annonce annonce = jeu.annonce(jeu.membre(), "63");

        MvcResult reponse = mvc.perform(get("/annonces/{id}", annonce.getId()).accept(MediaTypes.HAL_JSON)).andReturn();
        String etag = reponse.getResponse().getHeader(HttpHeaders.ETAG);
        String attendu = "\"0" + DigestUtils.md5DigestAsHex(reponse.getResponse().getContentAsByteArray()) + "\"";

        assertThat(etag).as("ETag fort = empreinte du corps").isEqualTo(attendu);
        mvc.perform(get("/annonces/{id}", annonce.getId()).accept(MediaTypes.HAL_JSON).header(HttpHeaders.IF_NONE_MATCH, etag))
                .andExpect(status().isNotModified());
    }

    @Test
    void les_representations_html_hal_anonyme_et_proprietaire_ont_des_etags_differents() throws Exception {
        Personne auteur = jeu.membre();
        Annonce annonce = jeu.annonce(auteur, "63");

        String hal = etag(get("/annonces/{id}", annonce.getId()).accept(MediaTypes.HAL_JSON));
        String html = etag(get("/annonces/{id}", annonce.getId()).accept(MediaType.TEXT_HTML));
        String halProprietaire = etag(get("/annonces/{id}", annonce.getId()).accept(MediaTypes.HAL_JSON).with(user(auteur.principal())));

        assertThat(hal).isNotEqualTo(html).isNotEqualTo(halProprietaire);
    }

    @Test
    void les_liens_d_action_ne_sont_proposes_qu_a_qui_a_le_droit() throws Exception {
        Personne auteur = jeu.membre();
        Annonce annonce = jeu.annonce(auteur, "63");

        mvc.perform(get("/annonces/{id}", annonce.getId()).accept(MediaTypes.HAL_JSON))
                .andExpect(jsonPath("$._links.modifier").doesNotExist())
                .andExpect(jsonPath("$._links.contacter").doesNotExist());
        mvc.perform(get("/annonces/{id}", annonce.getId()).accept(MediaTypes.HAL_JSON).with(user(auteur.principal())))
                .andExpect(jsonPath("$._links.modifier.href").exists())
                .andExpect(jsonPath("$._links.reservation.href").exists())
                .andExpect(jsonPath("$._links.contacter").doesNotExist());
        mvc.perform(get("/annonces/{id}", annonce.getId()).accept(MediaTypes.HAL_JSON).with(user(jeu.membre().principal())))
                .andExpect(jsonPath("$._links.contacter.href").exists())
                .andExpect(jsonPath("$._links.favori.href").exists())
                .andExpect(jsonPath("$._links.modifier").doesNotExist());
    }

    @Test
    void cache_public_pour_un_visiteur_prive_pour_un_membre() throws Exception {
        Annonce annonce = jeu.annonce(jeu.membre(), "63");

        mvc.perform(get("/annonces/{id}", annonce.getId()).accept(MediaTypes.HAL_JSON))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("public")))
                .andExpect(header().string(HttpHeaders.VARY, containsString("Accept")))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
        mvc.perform(get("/annonces/{id}", annonce.getId()).accept(MediaTypes.HAL_JSON).with(user(jeu.membre().principal())))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("private")));
        mvc.perform(get("/annonces/{id}", annonce.getId()).accept(MediaType.TEXT_HTML).with(user(jeu.membre().principal())))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(header().doesNotExist(HttpHeaders.ETAG));
    }

    @Test
    void un_visiteur_peut_faire_head_partout_ou_il_peut_faire_get() throws Exception {
        Annonce annonce = jeu.annonce(jeu.membre(), "63");

        for (String url : new String[] {"/", "/annonces", "/annonces/" + annonce.getId(), "/lots"}) {
            mvc.perform(head(url).accept(MediaTypes.HAL_JSON)).andExpect(status().isOk());
        }
        mvc.perform(head("/annonces/{id}", annonce.getId()).accept(MediaTypes.HAL_JSON))
                .andExpect(header().exists(HttpHeaders.ETAG));
    }

    @Test
    void l_auteur_peut_renvoyer_en_put_la_representation_lue_en_get() throws Exception {
        Personne auteur = jeu.membre();
        Annonce annonce = jeu.annonce(auteur, "63");
        MvcResult lecture = mvc.perform(get("/annonces/{id}", annonce.getId()).accept(MediaTypes.HAL_JSON)
                        .with(user(auteur.principal()))).andReturn();

        mvc.perform(put("/annonces/{id}", annonce.getId()).with(user(auteur.principal())).with(csrf())
                        .header(HttpHeaders.IF_MATCH, lecture.getResponse().getHeader(HttpHeaders.ETAG))
                        .contentType(MediaType.APPLICATION_JSON).accept(MediaTypes.HAL_JSON)
                        .content(lecture.getResponse().getContentAsString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.departementCode").value("63"));
    }

    @Test
    void publier_renvoie_201_avec_location_et_valide_le_contenu() throws Exception {
        Personne membre = jeu.membre();

        mvc.perform(post("/annonces").with(user(membre.principal())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).accept(MediaTypes.HAL_JSON).content(CORPS))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, containsString("/annonces/")))
                .andExpect(header().exists(HttpHeaders.ETAG))
                .andExpect(jsonPath("$.motsCles[0]").value("meuble"));
        mvc.perform(post("/annonces").with(user(membre.principal())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).accept(MediaTypes.HAL_JSON).content("{\"titre\":\"\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void un_mot_cle_null_est_refuse_proprement() throws Exception {
        mvc.perform(post("/annonces").with(user(jeu.membre().principal())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).accept(MediaTypes.HAL_JSON)
                        .content(CORPS.replace("[\"Meuble\"]", "[\"Meuble\", null]")))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void un_visiteur_doit_s_authentifier_pour_publier() throws Exception {
        mvc.perform(post("/annonces").with(csrf()).contentType(MediaType.APPLICATION_JSON).accept(MediaTypes.HAL_JSON).content(CORPS))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists(HttpHeaders.WWW_AUTHENTICATE));
        mvc.perform(get("/annonces/nouvelle").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string(HttpHeaders.LOCATION, containsString("/connexion")));
    }

    @Test
    void modifier_exige_if_match_et_refuse_un_etag_perime() throws Exception {
        Personne auteur = jeu.membre();
        Annonce annonce = jeu.annonce(auteur, "63");
        String etag = etag(get("/annonces/{id}", annonce.getId()).accept(MediaTypes.HAL_JSON).with(user(auteur.principal())));

        mvc.perform(put("/annonces/{id}", annonce.getId()).with(user(auteur.principal())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).accept(MediaTypes.HAL_JSON).content(CORPS))
                .andExpect(status().isPreconditionRequired());
        MvcResult modification = mvc.perform(put("/annonces/{id}", annonce.getId()).with(user(auteur.principal())).with(csrf())
                        .header(HttpHeaders.IF_MATCH, etag)
                        .contentType(MediaType.APPLICATION_JSON).accept(MediaTypes.HAL_JSON).content(CORPS))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, not(etag)))
                .andReturn();
        assertThat(modification.getResponse().getContentAsString()).contains("Table basse");
        mvc.perform(put("/annonces/{id}", annonce.getId()).with(user(auteur.principal())).with(csrf())
                        .header(HttpHeaders.IF_MATCH, etag)
                        .contentType(MediaType.APPLICATION_JSON).accept(MediaTypes.HAL_JSON).content(CORPS))
                .andExpect(status().isPreconditionFailed());
    }

    @Test
    void un_autre_membre_ne_peut_pas_modifier_et_une_annonce_retiree_repond_410() throws Exception {
        Personne auteur = jeu.membre();
        Annonce annonce = jeu.annonce(auteur, "63");

        mvc.perform(put("/annonces/{id}", annonce.getId()).with(user(jeu.membre().principal())).with(csrf())
                        .header(HttpHeaders.IF_MATCH, "*").contentType(MediaType.APPLICATION_JSON).accept(MediaTypes.HAL_JSON).content(CORPS))
                .andExpect(status().isForbidden());

        String etag = etag(get("/annonces/{id}", annonce.getId()).accept(MediaTypes.HAL_JSON).with(user(auteur.principal())));
        mvc.perform(delete("/annonces/{id}", annonce.getId()).with(user(auteur.principal())).with(csrf())
                        .header(HttpHeaders.IF_MATCH, etag).accept(MediaTypes.HAL_JSON))
                .andExpect(status().isNoContent());
        mvc.perform(get("/annonces/{id}", annonce.getId()).accept(MediaTypes.HAL_JSON)).andExpect(status().isGone());
    }

    @Test
    void la_recherche_filtre_et_refuse_un_tri_non_autorise() throws Exception {
        String motCle = Jeu.motCleUnique();
        Personne auteur = jeu.membre();
        jeu.annonce(auteur, "63", motCle);
        jeu.annonce(auteur, "75", motCle);

        mvc.perform(get("/annonces").param("motCle", motCle).param("departement", "63").accept(MediaTypes.HAL_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$._embedded.annonces[0].departementCode").value("63"));
        mvc.perform(get("/annonces").param("sort", "motDePasseHash").accept(MediaTypes.HAL_JSON))
                .andExpect(status().isBadRequest());
    }

    private String etag(RequestBuilder requete) throws Exception {
        return mvc.perform(requete).andReturn().getResponse().getHeader(HttpHeaders.ETAG);
    }
}
