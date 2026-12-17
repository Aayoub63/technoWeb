package fr.donetvous.accueil.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;

import fr.donetvous.annonce.application.AnnonceService;
import fr.donetvous.annonce.application.ConsultationAnnonces;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.Categorie;
import fr.donetvous.annonce.domaine.ContenuAnnonce;
import fr.donetvous.annonce.domaine.CriteresRecherche;
import fr.donetvous.annonce.domaine.Etat;
import fr.donetvous.annonce.domaine.ModeRemise;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.commun.securite.UtilisateurConnecte;
import fr.donetvous.compte.application.CompteService;
import fr.donetvous.compte.domaine.Genre;
import fr.donetvous.messagerie.application.ConversationService;
import fr.donetvous.reservation.application.ReservationService;
import fr.donetvous.support.Jeu;
import fr.donetvous.support.Jeu.Personne;
import fr.donetvous.support.TestIntegration;

/** Page d'accueil, catégories, genre déclaré (avatar) et page « Mes réservations ». */
class AccueilEtProfilTest extends TestIntegration {

    @Autowired
    private AnnonceService annonces;
    @Autowired
    private ConsultationAnnonces consultation;
    @Autowired
    private CompteService comptes;
    @Autowired
    private ConversationService conversations;
    @Autowired
    private ReservationService reservations;

    @Test
    void l_accueil_visiteur_presente_la_plateforme_sans_aucune_donnee_privee() throws Exception {
        Personne donneur = jeu.membre();
        Annonce annonce = annonces.publier(donneur.acteur(), contenu("Lampe accueil " + UUID.randomUUID(), Categorie.DECORATION));

        mvc.perform(get("/").accept(MediaType.TEXT_HTML))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Donnez une")))
                .andExpect(content().string(containsString(annonce.getTitre())))
                .andExpect(content().string(containsString("Maison et décoration")))
                .andExpect(content().string(not(containsString(donneur.email()))))
                .andExpect(content().string(not(containsString("@"))))
                .andExpect(content().string(not(containsString("csrf"))));
    }

    @Test
    void l_accueil_d_un_membre_est_personnalise_et_l_avatar_suit_le_genre_declare() throws Exception {
        String email = "accueil-" + UUID.randomUUID() + "@test.fr";
        var membre = comptes.inscrire(new CompteService.Inscription(email, "Inès", Jeu.MOT_DE_PASSE, Genre.FEMME));
        Personne personne = new Personne(membre.getId(), email, new Acteur(membre.getId(),
                membre.getRole()), new UtilisateurConnecte(membre.getId(), email,
                membre.getNomAffiche(), membre.getRole(), true, null));

        mvc.perform(get("/").with(user(personne.principal())).accept(MediaType.TEXT_HTML))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bonjour Inès")))
                .andExpect(content().string(containsString("/img/avatars/femme")));

        mvc.perform(post("/moi").with(user(personne.principal())).with(csrf()).accept(MediaType.TEXT_HTML)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED).param("_method", "patch").param("genre", ""))
                .andExpect(status().isSeeOther());
        mvc.perform(get("/moi").with(user(personne.principal())).accept(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("/img/avatars/neutre")));
    }

    @Test
    void le_genre_ne_figure_pas_sur_le_profil_public_mais_se_change_par_l_api() throws Exception {
        Personne membre = jeu.membre();

        mvc.perform(patch("/moi").with(user(membre.principal())).with(csrf()).accept(MediaTypes.HAL_JSON)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"genre\":\"HOMME\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.genre").value("HOMME"));
        mvc.perform(get("/utilisateurs/{id}", membre.id()).accept(MediaTypes.HAL_JSON))
                .andExpect(jsonPath("$.genre").doesNotExist())
                .andExpect(jsonPath("$.email").doesNotExist());
        mvc.perform(get("/utilisateurs/{id}", membre.id()).accept(MediaType.TEXT_HTML))
                .andExpect(content().string(not(containsString("/img/avatars/homme"))));
    }

    @Test
    void la_categorie_filtre_la_recherche_et_vaut_autres_objets_par_defaut_dans_l_api() throws Exception {
        Personne auteur = jeu.membre();
        String motCle = Jeu.motCleUnique();
        annonces.publier(auteur.acteur(), new ContenuAnnonce("Roman", "d", Categorie.LIVRES, Etat.BON, "63", null,
                ModeRemise.MAIN_PROPRE, Set.of(motCle)));
        annonces.publier(auteur.acteur(), new ContenuAnnonce("Chaise", "d", Categorie.MOBILIER, Etat.BON, "63", null,
                ModeRemise.MAIN_PROPRE, Set.of(motCle)));

        CriteresRecherche livres = CriteresRecherche.de(null, null, Categorie.LIVRES, null, null, List.of(motCle));
        assertThat(consultation.rechercher(livres, Pageable.unpaged()).getContent())
                .extracting(Annonce::getTitre).containsExactly("Roman");

        mvc.perform(post("/annonces").with(user(auteur.principal())).with(csrf()).accept(MediaTypes.HAL_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titre\":\"Sans catégorie\",\"description\":\"d\",\"etat\":\"BON\",\"departement\":\"63\",\"modeRemise\":\"MAIN_PROPRE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categorie").value("AUTRE"));
    }

    @Test
    void mes_reservations_montre_les_objets_recus_et_accordes() throws Exception {
        Personne donneur = jeu.membre();
        Personne beneficiaire = jeu.membre();
        Annonce annonce = annonces.publier(donneur.acteur(), contenu("Table réservée " + UUID.randomUUID(), Categorie.MOBILIER));
        conversations.contacterPourAnnonce(beneficiaire.acteur(), annonce.getId(), "Bonjour");
        reservations.reserverAnnonce(donneur.acteur(), annonce.getId(), beneficiaire.id());

        mvc.perform(get("/moi/reservations").with(user(beneficiaire.principal())).accept(MediaType.TEXT_HTML))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(annonce.getTitre())));
        mvc.perform(get("/moi/reservations").with(user(donneur.principal())).accept(MediaTypes.HAL_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accordees[0].titre").value(annonce.getTitre()))
                .andExpect(jsonPath("$.recues").isEmpty());
        mvc.perform(get("/moi/reservations").with(user(jeu.membre().principal())).accept(MediaTypes.HAL_JSON))
                .andExpect(jsonPath("$.recues").isEmpty())
                .andExpect(jsonPath("$.accordees").isEmpty());
    }

    private static ContenuAnnonce contenu(String titre, Categorie categorie) {
        return new ContenuAnnonce(titre, "Une description.", categorie, Etat.BON, "63", "Ville", ModeRemise.MAIN_PROPRE, Set.of());
    }
}
