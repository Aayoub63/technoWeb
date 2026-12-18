package fr.donetvous.administration.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.test.context.support.WithMockUser;

import fr.donetvous.administration.domaine.ActionModeration;
import fr.donetvous.annonce.application.ConsultationAnnonces;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.CriteresRecherche;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.support.Jeu;
import fr.donetvous.support.Jeu.Personne;
import fr.donetvous.support.TestIntegration;

class ModerationTest extends TestIntegration {

    @Autowired
    private ModerationService moderation;
    @Autowired
    private ConsultationAnnonces annonces;

    @Test
    @WithMockUser(roles = "MEMBRE")
    void le_service_de_moderation_refuse_un_membre_meme_sans_passer_par_l_url() {
        Annonce annonce = jeu.annonce(jeu.membre(), "63");

        assertThatThrownBy(() -> moderation.masquerAnnonce(jeu.membre().acteur(), annonce.getId(), "motif"))
                .isInstanceOf(AuthorizationDeniedException.class);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void masquer_exige_un_motif_retire_l_annonce_de_la_recherche_et_journalise() {
        Personne admin = jeu.admin();
        String motCle = Jeu.motCleUnique();
        Annonce annonce = jeu.annonce(jeu.membre(), "63", motCle);

        assertThatThrownBy(() -> moderation.masquerAnnonce(admin.acteur(), annonce.getId(), " "))
                .isInstanceOf(Erreurs.Invalide.class);
        moderation.masquerAnnonce(admin.acteur(), annonce.getId(), "Objet interdit");

        CriteresRecherche criteres = CriteresRecherche.de(null, null, null, null, null, List.of(motCle));
        assertThat(annonces.rechercher(criteres, Pageable.unpaged()).getTotalElements()).isZero();
        assertThat(moderation.journal(Pageable.ofSize(100)).getContent())
                .anySatisfy(action -> {
                    assertThat(action.getType()).isEqualTo(ActionModeration.Type.MASQUER);
                    assertThat(action.getCibleId()).isEqualTo(annonce.getId());
                    assertThat(action.getMotif()).isEqualTo("Objet interdit");
                });
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void un_admin_ne_se_suspend_pas_et_ne_suspend_pas_un_autre_admin() {
        Personne admin = jeu.admin();

        assertThatThrownBy(() -> moderation.suspendre(admin.acteur(), admin.id(), "test")).isInstanceOf(Erreurs.Conflit.class);
        assertThatThrownBy(() -> moderation.suspendre(admin.acteur(), jeu.admin().id(), "test")).isInstanceOf(Erreurs.Conflit.class);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void suspendre_masque_les_annonces_et_reactiver_les_restaure() {
        Personne admin = jeu.admin();
        Personne alice = jeu.membre();
        String motCle = Jeu.motCleUnique();
        jeu.annonce(alice, "63", motCle);
        CriteresRecherche criteres = CriteresRecherche.de(null, null, null, null, null, List.of(motCle));

        moderation.suspendre(admin.acteur(), alice.id(), "Abus répétés");
        assertThat(annonces.rechercher(criteres, Pageable.unpaged()).getTotalElements()).isZero();

        moderation.reactiver(admin.acteur(), alice.id(), "Erreur corrigée");
        assertThat(annonces.rechercher(criteres, Pageable.unpaged()).getTotalElements()).isOne();
    }
}
