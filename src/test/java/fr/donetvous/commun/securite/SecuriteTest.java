package fr.donetvous.commun.securite;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import fr.donetvous.annonce.application.AnnonceService;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.CriteresRecherche;
import fr.donetvous.messagerie.application.ConversationService;
import fr.donetvous.recherche.application.RechercheSauvegardeeService;
import fr.donetvous.support.Jeu.Personne;
import fr.donetvous.support.TestIntegration;

/**
 * Matrice des permissions : chaque rôle est testé sur les ressources des autres, côté serveur.
 * Masquer un bouton dans l'interface n'est jamais une mesure de sécurité.
 */
class SecuriteTest extends TestIntegration {

    @Autowired
    private ConversationService conversations;

    @Autowired
    private RechercheSauvegardeeService recherches;

    @Autowired
    private AnnonceService annonceService;

    @Test
    void les_donnees_privees_d_un_membre_sont_introuvables_pour_les_autres() throws Exception {
        Personne alice = jeu.membre();
        Personne bruno = jeu.membre();
        Personne intrus = jeu.membre();
        Annonce annonce = jeu.annonce(alice, "63");
        Long conversation = conversations.contacterPourAnnonce(bruno.acteur(), annonce.getId(), "Bonjour").conversation().getId();
        Long recherche = recherches.creer(alice.acteur(), "R", CriteresRecherche.de("x", null, null, null, null, List.of()), true).getId();

        mvc.perform(api(get("/conversations/{id}", conversation)).with(user(intrus.principal()))).andExpect(status().isNotFound());
        mvc.perform(api(get("/conversations/{id}/messages", conversation)).with(user(intrus.principal()))).andExpect(status().isNotFound());
        mvc.perform(api(post("/conversations/{id}/messages", conversation)).with(user(intrus.principal())).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"intrusion\"}")).andExpect(status().isNotFound());
        mvc.perform(api(get("/moi/recherches/{id}", recherche)).with(user(intrus.principal()))).andExpect(status().isNotFound());
        mvc.perform(api(get("/conversations/{id}", conversation)).with(user(alice.principal()))).andExpect(status().isOk());
        mvc.perform(api(get("/conversations/{id}", conversation)).with(user(bruno.principal()))).andExpect(status().isOk());
    }

    @Test
    void un_membre_n_accede_pas_a_l_administration_et_un_admin_n_agit_pas_comme_membre() throws Exception {
        Personne membre = jeu.membre();
        Personne admin = jeu.admin();
        Annonce annonce = jeu.annonce(membre, "63");

        mvc.perform(api(get("/admin/utilisateurs")).with(user(membre.principal()))).andExpect(status().isForbidden());
        mvc.perform(api(patch("/admin/annonces/{id}", annonce.getId())).with(user(membre.principal())).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"visibilite\":\"MASQUEE\",\"motif\":\"x\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(api(get("/admin/utilisateurs")).with(user(admin.principal()))).andExpect(status().isOk());
        mvc.perform(api(get("/moi/favoris")).with(user(admin.principal()))).andExpect(status().isForbidden());
        mvc.perform(api(put("/moi/favoris/{id}", annonce.getId())).with(user(admin.principal())).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void un_visiteur_recoit_401_en_api_et_une_redirection_en_html() throws Exception {
        mvc.perform(api(get("/moi/favoris")))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("Session")))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
        mvc.perform(get("/moi/favoris").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string(HttpHeaders.LOCATION, containsString("/connexion")));
    }

    @Test
    void toute_modification_exige_le_jeton_csrf() throws Exception {
        Personne membre = jeu.membre();
        Annonce annonce = jeu.annonce(jeu.membre(), "63");

        mvc.perform(api(put("/moi/favoris/{id}", annonce.getId())).with(user(membre.principal())))
                .andExpect(status().isForbidden());
        mvc.perform(api(put("/moi/favoris/{id}", annonce.getId())).with(user(membre.principal())).with(csrf()))
                .andExpect(status().isCreated());
        mvc.perform(api(put("/moi/favoris/{id}", annonce.getId())).with(user(membre.principal())).with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    void les_pages_publiques_anonymes_ne_creent_pas_de_session() throws Exception {
        Annonce annonce = jeu.annonce(jeu.membre(), "63");

        mvc.perform(get("/annonces").accept(MediaType.TEXT_HTML))
                .andExpect(status().isOk()).andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
        mvc.perform(get("/annonces/{id}", annonce.getId()).accept(MediaType.TEXT_HTML))
                .andExpect(status().isOk()).andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("public")));
    }

    @Test
    void les_reponses_privees_ne_sont_jamais_mises_en_cache() throws Exception {
        Personne membre = jeu.membre();

        mvc.perform(api(get("/moi")).with(user(membre.principal())))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")));
        mvc.perform(api(get("/moi/conversations")).with(user(membre.principal())))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")));
        mvc.perform(api(get("/csrf")).with(user(membre.principal())))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")));
    }

    @Test
    void un_favori_devenu_invisible_ne_montre_plus_que_son_titre() throws Exception {
        Personne alice = jeu.membre();
        Personne bruno = jeu.membre();
        Annonce annonce = jeu.annonce(alice, "63");
        mvc.perform(api(put("/moi/favoris/{id}", annonce.getId())).with(user(bruno.principal())).with(csrf()))
                .andExpect(status().isCreated());
        annonceService.masquer(annonce.getId(), "motif");

        mvc.perform(api(get("/moi/favoris")).with(user(bruno.principal())))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$._embedded.annonces[0].titre").value(annonce.getTitre()))
                .andExpect(jsonPath("$._embedded.annonces[0].description").doesNotExist())
                .andExpect(jsonPath("$._embedded.annonces[0]._links.modifier").doesNotExist());
    }

    @Test
    void un_tri_envoye_par_le_client_sur_une_liste_a_ordre_fixe_est_ignore() throws Exception {
        mvc.perform(api(get("/lots")).param("sort", "donneur.email")).andExpect(status().isOk());
        mvc.perform(api(get("/moi/conversations")).param("sort", "inconnu").with(user(jeu.membre().principal())))
                .andExpect(status().isOk());
    }

    @Test
    void les_fichiers_statiques_sont_en_cache_long_sans_vary() throws Exception {
        mvc.perform(get("/css/style.css"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HttpHeaders.VARY))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("max-age=31536000")));
    }

    private static MockHttpServletRequestBuilder api(MockHttpServletRequestBuilder requete) {
        return requete.accept(MediaTypes.HAL_JSON);
    }
}
