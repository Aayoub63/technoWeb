package fr.donetvous.reservation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;

import fr.donetvous.annonce.application.ConsultationAnnonces;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.Disponibilite;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.compte.application.CompteService;
import fr.donetvous.lot.application.LotService;
import fr.donetvous.lot.domaine.Lot;
import fr.donetvous.messagerie.application.ConversationService;
import fr.donetvous.messagerie.application.ConversationService.Ouverture;
import fr.donetvous.support.Jeu.Personne;
import fr.donetvous.support.TestIntegration;

class MessagerieEtReservationTest extends TestIntegration {

    @Autowired
    private ConversationService conversations;
    @Autowired
    private ReservationService reservations;
    @Autowired
    private ConsultationAnnonces annonces;
    @Autowired
    private LotService lots;
    @Autowired
    private CompteService comptes;

    @Test
    void contacter_deux_fois_reprend_la_meme_conversation() {
        Annonce annonce = jeu.annonce(jeu.membre(), "63");
        Personne bruno = jeu.membre();

        Ouverture premiere = conversations.contacterPourAnnonce(bruno.acteur(), annonce.getId(), "Bonjour");
        Ouverture seconde = conversations.contacterPourAnnonce(bruno.acteur(), annonce.getId(), "Toujours disponible ?");

        assertThat(premiere.nouvelle()).isTrue();
        assertThat(seconde.nouvelle()).isFalse();
        assertThat(seconde.conversation().getId()).isEqualTo(premiere.conversation().getId());
    }

    @Test
    void la_page_d_une_longue_conversation_montre_les_messages_les_plus_recents() {
        Annonce annonce = jeu.annonce(jeu.membre(), "63");
        Personne bruno = jeu.membre();
        Long conversation = conversations.contacterPourAnnonce(bruno.acteur(), annonce.getId(), "message 0").conversation().getId();
        for (int i = 1; i <= 204; i++) {
            conversations.envoyer(bruno.acteur(), conversation, "message " + i);
        }

        var affiches = conversations.derniersMessages(bruno.acteur(), conversation);

        assertThat(affiches).hasSize(200);
        assertThat(affiches.getLast().getContenu()).isEqualTo("message 204");
        assertThat(affiches.getFirst().getContenu()).isEqualTo("message 5");
    }

    @Test
    void les_non_lus_d_une_page_de_conversations_sont_comptes_ensemble() {
        Personne alice = jeu.membre();
        Personne bruno = jeu.membre();
        Long premiere = conversations.contacterPourAnnonce(bruno.acteur(), jeu.annonce(alice, "63").getId(), "a").conversation().getId();
        Long seconde = conversations.contacterPourAnnonce(bruno.acteur(), jeu.annonce(alice, "63").getId(), "b").conversation().getId();
        conversations.envoyer(bruno.acteur(), seconde, "c");

        var nonLus = conversations.nonLus(alice.acteur(), conversations.lister(alice.acteur(), Pageable.unpaged()).getContent());

        assertThat(nonLus).containsEntry(premiere, 1L).containsEntry(seconde, 2L);
        assertThat(conversations.nonLus(bruno.acteur(), conversations.consulter(bruno.acteur(), seconde))).isZero();
    }

    @Test
    void on_ne_se_contacte_pas_soi_meme() {
        Personne alice = jeu.membre();
        Annonce annonce = jeu.annonce(alice, "63");

        assertThatThrownBy(() -> conversations.contacterPourAnnonce(alice.acteur(), annonce.getId(), "Moi"))
                .isInstanceOf(Erreurs.Conflit.class);
    }

    @Test
    void reserver_exige_que_le_beneficiaire_ait_pris_contact() {
        Personne alice = jeu.membre();
        Personne bruno = jeu.membre();
        Annonce annonce = jeu.annonce(alice, "63");

        assertThatThrownBy(() -> reservations.reserverAnnonce(alice.acteur(), annonce.getId(), bruno.id()))
                .isInstanceOf(Erreurs.Conflit.class);

        conversations.contacterPourAnnonce(bruno.acteur(), annonce.getId(), "Je suis intéressé");
        reservations.reserverAnnonce(alice.acteur(), annonce.getId(), bruno.id());

        Annonce reservee = annonces.trouver(annonce.getId());
        assertThat(reservee.getDisponibilite()).isEqualTo(Disponibilite.RESERVEE);
        assertThat(reservee.estBeneficiaire(bruno.id())).isTrue();
        assertThat(reservations.consulterAnnonce(bruno.acteur(), annonce.getId()).beneficiaireId()).isEqualTo(bruno.id());
        assertThatThrownBy(() -> reservations.consulterAnnonce(jeu.membre().acteur(), annonce.getId()))
                .as("la réservation est privée").isInstanceOf(Erreurs.Introuvable.class);
    }

    @Test
    void le_beneficiaire_peut_se_desister() {
        Personne alice = jeu.membre();
        Personne bruno = jeu.membre();
        Annonce annonce = jeu.annonce(alice, "63");
        conversations.contacterPourAnnonce(bruno.acteur(), annonce.getId(), "Bonjour");
        reservations.reserverAnnonce(alice.acteur(), annonce.getId(), bruno.id());

        reservations.annulerAnnonce(bruno.acteur(), annonce.getId());

        assertThat(annonces.trouver(annonce.getId()).getDisponibilite()).isEqualTo(Disponibilite.DISPONIBLE);
    }

    @Test
    void reserver_un_lot_reserve_toutes_ses_annonces_sans_dupliquer_le_beneficiaire() {
        Personne alice = jeu.membre();
        Personne bruno = jeu.membre();
        Lot lot = lots.creer(alice.acteur(), "Lot", List.of(jeu.annonce(alice, "63").getId(), jeu.annonce(alice, "63").getId()));
        conversations.contacterPourLot(bruno.acteur(), lot.getId(), "Le lot m'intéresse");

        reservations.reserverLot(alice.acteur(), lot.getId(), bruno.id());

        assertThat(annonces.duLot(lot.getId())).allSatisfy(a -> {
            assertThat(a.getDisponibilite()).isEqualTo(Disponibilite.RESERVEE);
            assertThat(a.getBeneficiaire()).isNull();
        });
        assertThat(reservations.consulterLot(bruno.acteur(), lot.getId()).beneficiaireId()).isEqualTo(bruno.id());
    }

    @Test
    void on_n_ecrit_plus_a_un_compte_suspendu_ni_dans_un_lot_dissous() {
        Personne alice = jeu.membre();
        Personne bruno = jeu.membre();
        Annonce annonce = jeu.annonce(alice, "63");
        Long conversation = conversations.contacterPourAnnonce(bruno.acteur(), annonce.getId(), "Bonjour").conversation().getId();
        comptes.suspendre(bruno.id());

        assertThatThrownBy(() -> conversations.envoyer(alice.acteur(), conversation, "Réponse")).isInstanceOf(Erreurs.Conflit.class);

        Personne chloe = jeu.membre();
        Lot lot = lots.creer(alice.acteur(), "Lot", List.of(jeu.annonce(alice, "63").getId(), jeu.annonce(alice, "63").getId()));
        Long surLot = conversations.contacterPourLot(chloe.acteur(), lot.getId(), "Bonjour").conversation().getId();
        lots.dissoudre(alice.acteur(), lot.getId(), null);
        assertThatThrownBy(() -> conversations.envoyer(chloe.acteur(), surLot, "Encore là ?")).isInstanceOf(Erreurs.Conflit.class);
        assertThat(conversations.consulter(chloe.acteur(), surLot).getLot().getCompositionDissoute()).hasSize(2);
    }
}
