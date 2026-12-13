package fr.donetvous.annonce.domaine;

import static fr.donetvous.support.Fabrique.MAINTENANT;
import static fr.donetvous.support.Fabrique.annonce;
import static fr.donetvous.support.Fabrique.membre;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.compte.domaine.Utilisateur;
import fr.donetvous.support.Jeu;

/** Cycle de vie d'une annonce : règles métier testées sans base de données. */
class AnnonceTest {

    private final Utilisateur alice = membre(1);
    private final Utilisateur bruno = membre(2);

    @Test
    void une_annonce_publiee_est_disponible_et_visible_avec_des_mots_cles_normalises() {
        Annonce annonce = annonce(10, alice, "Vélo", "63", Etat.BON, ModeRemise.MAIN_PROPRE, "Vélo", " SPORT ");

        assertThat(annonce.getDisponibilite()).isEqualTo(Disponibilite.DISPONIBLE);
        assertThat(annonce.getVisibilite()).isEqualTo(Visibilite.VISIBLE);
        assertThat(annonce.getMotsCles()).containsExactlyInAnyOrder("velo", "sport");
        assertThat(annonce.getDatePublication()).isEqualTo(MAINTENANT);
    }

    @Test
    void la_reservation_identifie_le_beneficiaire_puis_peut_etre_annulee() {
        Annonce annonce = annonce(10, alice);

        annonce.reserverPour(bruno, MAINTENANT);
        assertThat(annonce.getDisponibilite()).isEqualTo(Disponibilite.RESERVEE);
        assertThat(annonce.estBeneficiaire(bruno.getId())).isTrue();

        annonce.annulerReservation(MAINTENANT);
        assertThat(annonce.getDisponibilite()).isEqualTo(Disponibilite.DISPONIBLE);
        assertThat(annonce.getBeneficiaire()).isNull();
    }

    @Test
    void on_ne_peut_pas_se_reserver_sa_propre_annonce() {
        Annonce annonce = annonce(10, alice);

        assertThatThrownBy(() -> annonce.reserverPour(alice, MAINTENANT)).isInstanceOf(Erreurs.Conflit.class);
    }

    @Test
    void une_annonce_donnee_ne_peut_plus_etre_modifiee_ni_retiree() {
        Annonce annonce = annonce(10, alice);
        annonce.reserverPour(bruno, MAINTENANT);
        annonce.marquerDonnee(MAINTENANT);

        assertThat(annonce.getDisponibilite()).isEqualTo(Disponibilite.DONNEE);
        assertThat(annonce.estBeneficiaire(bruno.getId())).as("le bénéficiaire est conservé").isTrue();
        assertThatThrownBy(() -> annonce.retirer(MAINTENANT)).isInstanceOf(Erreurs.Conflit.class);
        assertThatThrownBy(() -> annonce.modifier(Jeu.contenu("x", "63"),
                annonce.getDepartement(), MAINTENANT)).isInstanceOf(Erreurs.Conflit.class);
    }

    @Test
    void une_annonce_masquee_peut_seulement_etre_retiree() {
        Annonce annonce = annonce(10, alice);
        annonce.masquer("Contenu interdit", MAINTENANT);

        assertThatThrownBy(() -> annonce.marquerDonnee(MAINTENANT)).isInstanceOf(Erreurs.Conflit.class);
        assertThatThrownBy(() -> annonce.reserverPour(bruno, MAINTENANT)).isInstanceOf(Erreurs.Conflit.class);
        annonce.retirer(MAINTENANT);
        assertThat(annonce.getDisponibilite()).isEqualTo(Disponibilite.RETIREE);
    }

    @Test
    void une_annonce_dans_un_lot_ne_change_pas_de_statut_seule() {
        Annonce annonce = annonce(10, alice);
        annonce.rattacherAuLot(5L, MAINTENANT);

        assertThatThrownBy(() -> annonce.marquerDonnee(MAINTENANT)).isInstanceOf(Erreurs.Conflit.class);
        assertThatThrownBy(() -> annonce.retirer(MAINTENANT)).isInstanceOf(Erreurs.Conflit.class);
        assertThatThrownBy(() -> annonce.reserverPour(bruno, MAINTENANT)).isInstanceOf(Erreurs.Conflit.class);
        assertThatThrownBy(() -> annonce.rattacherAuLot(6L, MAINTENANT)).as("un seul lot à la fois").isInstanceOf(Erreurs.Conflit.class);
    }

    @Test
    void le_statut_recopie_depuis_le_lot_exige_le_bon_lot() {
        Annonce annonce = annonce(10, alice);
        annonce.rattacherAuLot(5L, MAINTENANT);

        annonce.appliquerStatutDuLot(5L, Disponibilite.RESERVEE, MAINTENANT);
        assertThat(annonce.getDisponibilite()).isEqualTo(Disponibilite.RESERVEE);
        assertThat(annonce.getBeneficiaire()).as("le bénéficiaire est porté par le lot").isNull();
        assertThatThrownBy(() -> annonce.appliquerStatutDuLot(6L, Disponibilite.DONNEE, MAINTENANT))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void une_annonce_d_un_auteur_suspendu_n_est_plus_consultable_publiquement() {
        Annonce annonce = annonce(10, alice);
        assertThat(annonce.estConsultablePubliquement()).isTrue();

        alice.suspendre();

        assertThat(annonce.estConsultablePubliquement()).isFalse();
    }
}
