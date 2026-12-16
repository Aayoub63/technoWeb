package fr.donetvous.recherche.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import fr.donetvous.annonce.application.AnnonceService;
import fr.donetvous.annonce.application.ConsultationAnnonces;
import fr.donetvous.recherche.domaine.RechercheSauvegardeeRepository;
import fr.donetvous.support.Jeu;
import fr.donetvous.support.Jeu.Personne;
import fr.donetvous.support.TestIntegration;

/** Si la création des notifications échoue, la publication est annulée : tout ou rien. */
class NotificationsAtomiciteTest extends TestIntegration {

    @MockitoBean
    private RechercheSauvegardeeRepository recherches;

    @Autowired
    private AnnonceService annonces;
    @Autowired
    private ConsultationAnnonces consultation;

    @Test
    void un_echec_de_l_ecouteur_annule_la_publication() {
        when(recherches.candidates(any(), any(), any(), any(), any(), any())).thenThrow(new IllegalStateException("panne simulée"));
        Personne alice = jeu.membre();

        assertThatThrownBy(() -> annonces.publier(alice.acteur(), Jeu.contenu("Annonce", "63")))
                .isInstanceOf(IllegalStateException.class);
        assertThat(consultation.deLAuteur(alice.acteur(), Pageable.unpaged()).getTotalElements()).isZero();
    }
}
