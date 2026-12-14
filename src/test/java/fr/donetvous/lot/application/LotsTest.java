package fr.donetvous.lot.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import fr.donetvous.annonce.application.ConsultationAnnonces;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.Disponibilite;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.lot.domaine.AnnonceArchivee;
import fr.donetvous.lot.domaine.Lot;
import fr.donetvous.lot.domaine.StatutLot;
import fr.donetvous.support.Jeu.Personne;
import fr.donetvous.support.TestIntegration;

class LotsTest extends TestIntegration {

    @Autowired
    private LotService lots;
    @Autowired
    private ConsultationLots consultation;
    @Autowired
    private ConsultationAnnonces annonces;
    @Autowired
    private PlatformTransactionManager transactions;

    @Test
    void un_lot_regroupe_au_moins_deux_annonces_du_meme_donneur() {
        Personne alice = jeu.membre();
        Annonce a = jeu.annonce(alice, "63");
        Annonce b = jeu.annonce(alice, "63");
        Annonce deBruno = jeu.annonce(jeu.membre(), "63");

        assertThatThrownBy(() -> lots.creer(alice.acteur(), "Lot", List.of(a.getId()))).isInstanceOf(Erreurs.Invalide.class);
        assertThatThrownBy(() -> lots.creer(alice.acteur(), "Lot", List.of(a.getId(), deBruno.getId())))
                .isInstanceOf(Erreurs.Conflit.class);

        Lot lot = lots.creer(alice.acteur(), "Lot", List.of(a.getId(), b.getId()));
        assertThat(annonces.duLot(lot.getId())).extracting(Annonce::getId).containsExactlyInAnyOrder(a.getId(), b.getId());
        assertThatThrownBy(() -> lots.creer(alice.acteur(), "Autre", List.of(a.getId(), jeu.annonce(alice, "63").getId())))
                .as("une annonce n'appartient qu'à un lot").isInstanceOf(Erreurs.Conflit.class);
    }

    @Test
    void retirer_la_deuxieme_annonce_est_refuse_il_faut_dissoudre() {
        Personne alice = jeu.membre();
        Lot lot = lotDe(alice, 2);
        Long premiere = annonces.duLot(lot.getId()).getFirst().getId();

        assertThatThrownBy(() -> lots.retirerAnnonce(alice.acteur(), lot.getId(), premiere)).isInstanceOf(Erreurs.Conflit.class);
    }

    @Test
    void la_dissolution_garde_un_instantane_et_libere_les_annonces() {
        Personne alice = jeu.membre();
        Lot lot = lotDe(alice, 2);
        List<Annonce> contenu = annonces.duLot(lot.getId());

        lots.dissoudre(alice.acteur(), lot.getId(), null);

        Lot dissous = consultation.trouver(lot.getId());
        assertThat(dissous.getStatut()).isEqualTo(StatutLot.DISSOUS);
        assertThat(dissous.getCompositionDissoute()).extracting(AnnonceArchivee::annonceId)
                .containsExactlyInAnyOrderElementsOf(contenu.stream().map(Annonce::getId).toList());
        assertThat(annonces.duLot(lot.getId())).isEmpty();
        assertThat(annonces.trouver(contenu.getFirst().getId()).getLotId()).isNull();
    }

    @Test
    void donner_le_lot_donne_toutes_ses_annonces_d_un_bloc() {
        Personne alice = jeu.membre();
        Lot lot = lotDe(alice, 3);

        lots.marquerDonne(alice.acteur(), lot.getId(), null);

        assertThat(annonces.duLot(lot.getId())).extracting(Annonce::getDisponibilite).containsOnly(Disponibilite.DONNEE);
    }

    @Test
    void le_titre_d_un_lot_est_valide_par_le_domaine_quel_que_soit_le_client() {
        Personne alice = jeu.membre();
        Lot lot = lotDe(alice, 2);

        assertThatThrownBy(() -> lots.renommer(alice.acteur(), lot.getId(), "   ", null)).isInstanceOf(Erreurs.Invalide.class);
        assertThatThrownBy(() -> lots.renommer(alice.acteur(), lot.getId(), "x".repeat(101), null)).isInstanceOf(Erreurs.Invalide.class);
    }

    @Test
    void seul_le_donneur_modifie_le_lot() {
        Lot lot = lotDe(jeu.membre(), 2);

        assertThatThrownBy(() -> lots.dissoudre(jeu.membre().acteur(), lot.getId(), null)).isInstanceOf(Erreurs.AccesRefuse.class);
    }

    /**
     * Concurrence reproductible, sans thread : la transaction extérieure retire une annonce,
     * une transaction intérieure indépendante (REQUIRES_NEW) en retire une autre et valide.
     * Sans verrou sur le lot, le lot de 3 annonces finirait avec une seule.
     */
    @Test
    void deux_retraits_simultanes_ne_peuvent_pas_vider_le_lot() {
        Personne alice = jeu.membre();
        Lot lot = lotDe(alice, 3);
        List<Annonce> contenu = annonces.duLot(lot.getId());
        TransactionTemplate exterieure = new TransactionTemplate(transactions);
        TransactionTemplate interieure = new TransactionTemplate(transactions);
        interieure.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(() -> exterieure.executeWithoutResult(statut -> {
            lots.retirerAnnonce(alice.acteur(), lot.getId(), contenu.get(0).getId());
            interieure.executeWithoutResult(s -> lots.retirerAnnonce(alice.acteur(), lot.getId(), contenu.get(1).getId()));
        })).isInstanceOf(OptimisticLockingFailureException.class);

        assertThat(annonces.duLot(lot.getId())).hasSize(2);
    }

    private Lot lotDe(Personne donneur, int taille) {
        List<Long> ids = java.util.stream.IntStream.range(0, taille).mapToObj(i -> jeu.annonce(donneur, "63").getId()).toList();
        return lots.creer(donneur.acteur(), "Lot de test", ids);
    }
}
