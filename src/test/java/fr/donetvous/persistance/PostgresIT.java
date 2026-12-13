package fr.donetvous.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import fr.donetvous.annonce.application.ConsultationAnnonces;
import fr.donetvous.annonce.domaine.CriteresRecherche;
import fr.donetvous.commun.securite.LimiteurConnexions;
import fr.donetvous.commun.securite.TentativeConnexionRepository;
import fr.donetvous.support.Jeu;
import fr.donetvous.support.Jeu.Personne;

/**
 * Même application sur un vrai PostgreSQL : migrations Flyway propres à PostgreSQL, validation
 * du schéma par Hibernate, contraintes SQL et recherche. Lancé seulement avec -Ppostgres ;
 * ignoré automatiquement si Docker n'est pas disponible.
 */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@Import(Jeu.class)
class PostgresIT extends ContraintesSqlCas {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private Jeu jeu;
    @Autowired
    private ConsultationAnnonces annonces;
    @Autowired
    private TentativeConnexionRepository tentatives;

    @Test
    void la_recherche_par_mots_cles_pagine_sans_doublon() {
        String motCle = Jeu.motCleUnique();
        Personne alice = jeu.membre();
        jeu.annonce(alice, "63", motCle, "autre");
        jeu.annonce(alice, "63", motCle);

        CriteresRecherche criteres = CriteresRecherche.de(null, "63", null, null, null, List.of(motCle, "autre"));

        assertThat(annonces.rechercher(criteres, Pageable.ofSize(10)).getTotalElements()).isEqualTo(2);
        assertThat(jdbc.queryForObject("select version()", String.class)).contains("PostgreSQL");
    }

    @Test
    void les_echecs_de_connexion_simultanes_sont_tous_comptes() throws Exception {
        LimiteurConnexions limiteur = new LimiteurConnexions(tentatives, Clock.systemUTC());
        ExecutorService taches = Executors.newFixedThreadPool(8);
        for (int i = 0; i < 40; i++) {
            taches.submit(() -> limiteur.echec("concurrence@test.fr", "10.9.9.9"));
        }
        taches.shutdown();
        assertThat(taches.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

        assertThat(jdbc.queryForObject("select echecs from tentative_connexion where cle = 'ip:10.9.9.9'", Integer.class))
                .isEqualTo(40);
    }
}
