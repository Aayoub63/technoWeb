package fr.donetvous.annonce.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import fr.donetvous.administration.application.ModerationService;
import fr.donetvous.annonce.application.AnnonceService;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.CriteresRecherche;
import fr.donetvous.favori.application.FavoriService;
import fr.donetvous.lot.application.LotService;
import fr.donetvous.messagerie.application.ConversationService;
import fr.donetvous.recherche.application.RechercheSauvegardeeService;
import fr.donetvous.support.Jeu;
import fr.donetvous.support.Jeu.Personne;
import fr.donetvous.support.TestIntegration;

/**
 * Toutes les listes HTML paginées, au-delà d'une page (10 éléments par défaut) : première page,
 * page du milieu, dernière page, et filtres conservés dans les liens de navigation.
 */
class PagesHtmlTest extends TestIntegration {

    private static final Pattern NUMEROTATION = Pattern.compile("Page (\\d+) sur (\\d+)");

    @Autowired
    private AnnonceService annonces;
    @Autowired
    private LotService lots;
    @Autowired
    private FavoriService favoris;
    @Autowired
    private RechercheSauvegardeeService recherches;
    @Autowired
    private ConversationService conversations;
    @Autowired
    private ModerationService moderation;

    @Test
    void la_recherche_filtree_se_pagine_en_gardant_ses_filtres() throws Exception {
        Personne auteur = jeu.membre();
        String motCle = Jeu.motCleUnique();
        String marqueur = marqueur();
        publier(auteur, marqueur, "63", motCle, 21);
        publier(auteur, marqueur, "75", motCle, 5); // exclues par le filtre de département

        String url = "/annonces?motCle=" + motCle + "&departement=63";
        verifierPagination(url, null, 3, marqueur, 1);
        String milieu = contenu(url + "&page=1", null);
        assertThat(milieu).contains("motCle=" + motCle, "departement=63", "page=0", "page=2");
    }

    @Test
    void mes_annonces_et_mes_lots_se_paginent() throws Exception {
        Personne membre = jeu.membre();
        String marqueur = marqueur();
        List<Annonce> publiees = publier(membre, marqueur, "63", Jeu.motCleUnique(), 22);
        verifierPagination("/moi/annonces", membre, 3, marqueur, 2);

        String marqueurLots = marqueur();
        for (int i = 0; i < 11; i++) {
            lots.creer(membre.acteur(), marqueurLots + " lot " + i,
                    List.of(publiees.get(2 * i).getId(), publiees.get(2 * i + 1).getId()));
        }
        verifierPagination("/moi/lots", membre, 2, marqueurLots, 1);
        verifierPaginationGlobale("/lots", null);
    }

    @Test
    void favoris_notifications_et_conversations_se_paginent() throws Exception {
        Personne membre = jeu.membre();
        Personne donneur = jeu.membre();
        String motCle = Jeu.motCleUnique();
        recherches.creer(membre.acteur(), "Alerte", CriteresRecherche.de(null, null, null, null, null, List.of(motCle)), true);
        String marqueur = marqueur();
        for (Annonce annonce : publier(donneur, marqueur, "63", motCle, 11)) {
            favoris.ajouter(membre.acteur(), annonce.getId());
            conversations.contacterPourAnnonce(membre.acteur(), annonce.getId(), "Bonjour");
        }

        verifierPagination("/moi/favoris", membre, 2, marqueur, 1);
        verifierPagination("/moi/notifications", membre, 2, marqueur, 1);
        verifierPagination("/moi/conversations", membre, 2, marqueur, 1);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void les_listes_d_administration_se_paginent_avec_leur_filtre() throws Exception {
        Personne admin = jeu.admin();
        Personne auteur = jeu.membre();
        for (Annonce annonce : publier(auteur, marqueur(), "63", Jeu.motCleUnique(), 11)) {
            moderation.masquerAnnonce(admin.acteur(), annonce.getId(), "Test de pagination");
        }
        for (int i = 0; i < 11; i++) {
            moderation.suspendre(admin.acteur(), jeu.membre().id(), "Test de pagination");
        }
        // Le journal affiche 50 actions par page.
        Annonce allerRetour = jeu.annonce(auteur, "63");
        for (int i = 0; i < 15; i++) {
            moderation.masquerAnnonce(admin.acteur(), allerRetour.getId(), "Aller");
            moderation.reafficherAnnonce(admin.acteur(), allerRetour.getId(), "Retour");
        }

        verifierPaginationGlobale("/admin/annonces?visibilite=MASQUEE", admin);
        verifierPaginationGlobale("/admin/utilisateurs?statut=SUSPENDU", admin);
        verifierPaginationGlobale("/admin/journal", admin);
        assertThat(contenu("/admin/annonces?visibilite=MASQUEE&page=1", admin)).contains("visibilite=MASQUEE&amp;page=0");
    }

    /** Liste dont on connaît le contenu exact : nombre de pages et d'éléments vérifiés. */
    private void verifierPagination(String url, Personne qui, int pages, String marqueur, int surLaDernierePage) throws Exception {
        String premiere = contenu(url, qui);
        assertThat(premiere).contains("Page 1 sur " + pages, "Suivante").doesNotContain("Précédente");
        assertThat(occurrences(premiere, marqueur)).isEqualTo(10);

        if (pages >= 3) {
            assertThat(contenu(avecPage(url, 1), qui)).contains("Page 2 sur " + pages, "Précédente", "Suivante");
        }
        String derniere = contenu(avecPage(url, pages - 1), qui);
        assertThat(derniere).contains("Page " + pages + " sur " + pages, "Précédente").doesNotContain("Suivante");
        assertThat(occurrences(derniere, marqueur)).isEqualTo(surLaDernierePage);
    }

    /** Liste partagée avec les autres tests : on vérifie la navigation, pas le nombre exact d'éléments. */
    private void verifierPaginationGlobale(String url, Personne qui) throws Exception {
        String premiere = contenu(url, qui);
        Matcher numerotation = NUMEROTATION.matcher(premiere);
        assertThat(numerotation.find()).as("pagination affichée sur " + url).isTrue();
        int pages = Integer.parseInt(numerotation.group(2));
        assertThat(pages).isGreaterThan(1);
        assertThat(premiere).contains("Suivante").doesNotContain("Précédente");
        assertThat(contenu(avecPage(url, pages - 1), qui)).contains("Page " + pages + " sur " + pages, "Précédente")
                .doesNotContain("Suivante");
    }

    private List<Annonce> publier(Personne auteur, String marqueur, String departement, String motCle, int nombre) {
        List<Annonce> publiees = new ArrayList<>();
        for (int i = 0; i < nombre; i++) {
            publiees.add(annonces.publier(auteur.acteur(), Jeu.contenu(marqueur + " n°" + i, departement, motCle)));
        }
        return publiees;
    }

    private String contenu(String url, Personne qui) throws Exception {
        MockHttpServletRequestBuilder requete = get(url).accept(MediaType.TEXT_HTML);
        if (qui != null) {
            requete.with(user(qui.principal()));
        }
        return mvc.perform(requete).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private static String avecPage(String url, int page) {
        return url + (url.contains("?") ? "&" : "?") + "page=" + page;
    }

    private static int occurrences(String texte, String motif) {
        return texte.split(Pattern.quote(motif), -1).length - 1;
    }

    private static String marqueur() {
        return "Pagination-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
