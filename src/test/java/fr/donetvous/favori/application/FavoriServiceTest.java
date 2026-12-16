package fr.donetvous.favori.application;

import static fr.donetvous.support.Fabrique.annonce;
import static fr.donetvous.support.Fabrique.membre;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import fr.donetvous.annonce.application.ConsultationAnnonces;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.commun.securite.Role;
import fr.donetvous.compte.application.CompteService;
import fr.donetvous.favori.domaine.FavoriRepository;
import fr.donetvous.support.Fabrique;

@ExtendWith(MockitoExtension.class)
class FavoriServiceTest {

    @Mock
    private FavoriRepository favoris;
    @Mock
    private ConsultationAnnonces annonces;
    @Mock
    private CompteService comptes;

    private FavoriService service;
    private final Acteur bruno = new Acteur(2L, Role.MEMBRE);
    private final Annonce annonceDAlice = annonce(10, membre(1));

    @BeforeEach
    void preparer() {
        service = new FavoriService(favoris, annonces, comptes, Clock.fixed(Fabrique.MAINTENANT, ZoneOffset.UTC));
        when(annonces.consulter(any(), any())).thenReturn(annonceDAlice);
    }

    @Test
    void ajouter_cree_le_favori_la_premiere_fois() {
        when(comptes.exiger(2L)).thenReturn(membre(2));

        assertThat(service.ajouter(bruno, 10L)).isTrue();
        verify(favoris).saveAndFlush(any());
    }

    @Test
    void ajouter_deux_fois_est_idempotent() {
        when(favoris.existsByUtilisateurIdAndAnnonceId(2L, 10L)).thenReturn(true);

        assertThat(service.ajouter(bruno, 10L)).isFalse();
        verify(favoris, never()).saveAndFlush(any());
    }

    @Test
    void un_ajout_simultane_rejete_par_la_contrainte_d_unicite_reste_idempotent() {
        when(comptes.exiger(2L)).thenReturn(membre(2));
        when(favoris.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uq_favori"));

        assertThat(service.ajouter(bruno, 10L)).isFalse();
    }

    @Test
    void on_ne_peut_pas_mettre_sa_propre_annonce_en_favori() {
        Acteur alice = new Acteur(1L, Role.MEMBRE);

        assertThatThrownBy(() -> service.ajouter(alice, 10L)).isInstanceOf(Erreurs.Conflit.class);
        verify(favoris, never()).saveAndFlush(any());
    }
}
