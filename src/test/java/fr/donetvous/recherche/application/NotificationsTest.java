package fr.donetvous.recherche.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;

import fr.donetvous.annonce.application.AnnonceService;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.CriteresRecherche;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.compte.application.CompteService;
import fr.donetvous.support.Jeu;
import fr.donetvous.support.Jeu.Personne;
import fr.donetvous.support.TestIntegration;

/** Notifications : créées à la publication, dans la même transaction, pour les seules recherches concernées. */
class NotificationsTest extends TestIntegration {

    @Autowired
    private RechercheSauvegardeeService recherches;
    @Autowired
    private NotificationService notifications;
    @Autowired
    private AnnonceService annonces;
    @Autowired
    private CompteService comptes;

    @Test
    void une_nouvelle_annonce_correspondante_cree_une_seule_notification() {
        String motCle = Jeu.motCleUnique();
        Personne chloe = jeu.membre();
        recherches.creer(chloe.acteur(), "Vélos 63", CriteresRecherche.de(null, "63", null, null, null, List.of(motCle)), true);

        Annonce correspondante = jeu.annonce(jeu.membre(), "63", motCle);
        jeu.annonce(jeu.membre(), "75", motCle);

        assertThat(notifications.lister(chloe.acteur(), false, Pageable.unpaged()).getContent())
                .singleElement().satisfies(n -> assertThat(n.getAnnonce().getId()).isEqualTo(correspondante.getId()));
    }

    @Test
    void pas_de_notification_si_les_alertes_sont_desactivees() {
        String motCle = Jeu.motCleUnique();
        Personne chloe = jeu.membre();
        Long recherche = recherches.creer(chloe.acteur(), "R", critere(motCle), true).getId();
        recherches.changerNotifications(chloe.acteur(), recherche, false);

        jeu.annonce(jeu.membre(), "63", motCle);

        assertThat(notifications.nombreNonLues(chloe.acteur())).isZero();
    }

    @Test
    void l_auteur_n_est_pas_notifie_de_sa_propre_annonce() {
        String motCle = Jeu.motCleUnique();
        Personne alice = jeu.membre();
        recherches.creer(alice.acteur(), "R", critere(motCle), true);

        jeu.annonce(alice, "63", motCle);

        assertThat(notifications.nombreNonLues(alice.acteur())).isZero();
    }

    @Test
    void un_compte_suspendu_ne_recoit_plus_de_notification() {
        String motCle = Jeu.motCleUnique();
        Personne chloe = jeu.membre();
        recherches.creer(chloe.acteur(), "R", critere(motCle), true);
        comptes.suspendre(chloe.id());

        jeu.annonce(jeu.membre(), "63", motCle);

        assertThat(notifications.nombreNonLues(chloe.acteur())).isZero();
    }

    @Test
    void modifier_une_annonce_ne_notifie_pas() {
        String motCle = Jeu.motCleUnique();
        Personne chloe = jeu.membre();
        Personne alice = jeu.membre();
        Annonce annonce = jeu.annonce(alice, "63", "autre");
        recherches.creer(chloe.acteur(), "R", critere(motCle), true);

        annonces.modifier(alice.acteur(), annonce.getId(), Jeu.contenu("Titre", "63", motCle), null);

        assertThat(notifications.nombreNonLues(chloe.acteur())).isZero();
    }

    @Test
    void marquer_lue_ne_concerne_que_ses_propres_notifications() {
        String motCle = Jeu.motCleUnique();
        Personne chloe = jeu.membre();
        recherches.creer(chloe.acteur(), "R", critere(motCle), true);
        jeu.annonce(jeu.membre(), "63", motCle);
        Long id = notifications.lister(chloe.acteur(), true, Pageable.unpaged()).getContent().getFirst().getId();

        assertThatThrownBy(() -> notifications.marquerLue(jeu.membre().acteur(), id))
                .isInstanceOf(Erreurs.Introuvable.class);
        notifications.marquerLue(chloe.acteur(), id);
        assertThat(notifications.nombreNonLues(chloe.acteur())).isZero();
    }

    @Test
    void deux_recherches_d_un_meme_membre_ne_portent_pas_le_meme_nom() {
        Personne chloe = jeu.membre();
        recherches.creer(chloe.acteur(), "Vélos", critere(Jeu.motCleUnique()), true);

        assertThatThrownBy(() -> recherches.creer(chloe.acteur(), "Vélos", critere("autre"), true))
                .isInstanceOf(Erreurs.Conflit.class);
        recherches.creer(jeu.membre().acteur(), "Vélos", critere("autre"), true);
    }

    private static CriteresRecherche critere(String motCle) {
        return CriteresRecherche.de(null, null, null, null, null, List.of(motCle));
    }
}
