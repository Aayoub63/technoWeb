package fr.donetvous.annonce.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.support.Jeu.Personne;
import fr.donetvous.support.TestIntegration;

/** Parcours HTML : formulaires, _method, Post/Redirect/Get et contrôle de concurrence par version. */
class FormulairesHtmlTest extends TestIntegration {

    @Test
    void publier_par_formulaire_redirige_en_303_vers_l_annonce() throws Exception {
        Personne membre = jeu.membre();

        mvc.perform(post("/annonces").with(user(membre.principal())).with(csrf()).accept(MediaType.TEXT_HTML)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("titre", "Lampe de bureau").param("description", "Fonctionne très bien.")
                        .param("categorie", "DECORATION").param("etat", "BON").param("departementCode", "63").param("modeRemise", "MAIN_PROPRE")
                        .param("motsCles", "lampe, bureau"))
                .andExpect(status().isSeeOther())
                .andExpect(header().string(HttpHeaders.LOCATION, matchesPattern(".*/annonces/\\d+")));
    }

    @Test
    void un_formulaire_invalide_est_reaffiche_avec_les_erreurs() throws Exception {
        mvc.perform(post("/annonces").with(user(jeu.membre().principal())).with(csrf()).accept(MediaType.TEXT_HTML)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED).param("titre", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Le titre est obligatoire.")));
    }

    @Test
    void une_modification_basee_sur_une_version_perimee_est_refusee() throws Exception {
        Personne auteur = jeu.membre();
        Annonce annonce = jeu.annonce(auteur, "63");

        mvc.perform(post("/annonces/{id}", annonce.getId()).with(user(auteur.principal())).with(csrf()).accept(MediaType.TEXT_HTML)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("_method", "put").param("version", String.valueOf(annonce.getVersion() + 5))
                        .param("titre", "Nouveau titre").param("description", "d").param("categorie", "DECORATION").param("etat", "BON")
                        .param("departementCode", "63").param("modeRemise", "MAIN_PROPRE"))
                .andExpect(status().isConflict())
                .andExpect(content().string(containsString("modifiée entre-temps")));
    }

    @Test
    void marquer_donnee_par_formulaire_puis_la_page_le_montre() throws Exception {
        Personne auteur = jeu.membre();
        Annonce annonce = jeu.annonce(auteur, "63");

        mvc.perform(post("/annonces/{id}", annonce.getId()).with(user(auteur.principal())).with(csrf()).accept(MediaType.TEXT_HTML)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("_method", "patch").param("version", String.valueOf(annonce.getVersion())))
                .andExpect(status().isSeeOther());
        mvc.perform(get("/annonces/{id}", annonce.getId())
                        .accept(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("Donnée")));
    }

    @Test
    void un_membre_ne_peut_pas_retirer_l_annonce_d_un_autre_par_formulaire() throws Exception {
        Annonce annonce = jeu.annonce(jeu.membre(), "63");

        mvc.perform(post("/annonces/{id}", annonce.getId()).with(user(jeu.membre().principal())).with(csrf()).accept(MediaType.TEXT_HTML)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("_method", "delete").param("version", "0"))
                .andExpect(status().isForbidden());
    }
}
