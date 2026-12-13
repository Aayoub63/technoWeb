package fr.donetvous.persistance;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Invariants garantis par la base elle-même (pas seulement par le code Java). Les mêmes cas
 * tournent sur H2 (build par défaut) et sur PostgreSQL (profil -Ppostgres, Testcontainers).
 * Chaque cas s'exécute sur des lignes neuves dont les identifiants sont décalés de {@code b}.
 */
public abstract class ContraintesSqlCas {

    @Autowired
    protected JdbcTemplate jdbc;

    private long b;

    @BeforeEach
    void preparerDonnees() {
        b = 1_000_000L + (System.nanoTime() % 1_000_000L) * 10;
        for (int i = 1; i <= 3; i++) {
            jdbc.update("insert into utilisateur (id, email, nom_affiche, mot_de_passe_hash, role, statut, date_inscription, version) "
                    + "values (?, ?, 'U', 'h', 'MEMBRE', 'ACTIF', current_timestamp, 0)", b + i, "u" + (b + i) + "@test.fr");
        }
        jdbc.update("insert into lot (id, titre, donneur_id, statut, date_creation, date_modification, version) "
                + "values (?, 'Lot', ?, 'DISPONIBLE', current_timestamp, current_timestamp, 0)", b + 10, b + 1);
        insererAnnonce(b + 100, b + 1, b + 10, "DISPONIBLE", null);
        insererAnnonce(b + 101, b + 2, null, "DISPONIBLE", null);
        jdbc.update(conversation(), b + 200, b + 100, null, b + 1, b + 2);
    }

    static Stream<Arguments> cas() {
        return Stream.of(
                Arguments.of("annonce d'un autre donneur dans le lot", false, "A:2:+10:DISPONIBLE:-"),
                Arguments.of("annonce sans lot (MATCH SIMPLE)", true, "A:3:-:DISPONIBLE:-"),
                Arguments.of("lot inexistant", false, "A:1:+999:DISPONIBLE:-"),
                Arguments.of("réservée individuelle sans bénéficiaire", false, "A:1:-:RESERVEE:-"),
                Arguments.of("réservée individuelle avec bénéficiaire", true, "A:1:-:RESERVEE:2"),
                Arguments.of("bénéficiaire égal à l'auteur", false, "A:1:-:RESERVEE:1"),
                Arguments.of("bénéficiaire sur une annonce de lot", false, "A:1:+10:RESERVEE:2"),
                Arguments.of("annonce de lot réservée, bénéficiaire porté par le lot", true, "A:1:+10:RESERVEE:-"),
                Arguments.of("bénéficiaire sur une annonce disponible", false, "A:1:-:DISPONIBLE:2"),
                Arguments.of("lot réservé sans bénéficiaire", false, "L:RESERVE:-"),
                Arguments.of("lot réservé avec bénéficiaire", true, "L:RESERVE:2"),
                Arguments.of("lot disponible avec bénéficiaire", false, "L:DISPONIBLE:2"),
                Arguments.of("bénéficiaire du lot égal au donneur", false, "L:RESERVE:1"),
                Arguments.of("conversation en double sur l'annonce", false, "C:+100:-:1:2"),
                Arguments.of("donneur qui n'est pas l'auteur de l'annonce", false, "C:+100:-:2:3"),
                Arguments.of("conversation sur deux sujets", false, "C:+100:+10:1:3"),
                Arguments.of("conversation sans sujet", false, "C:-:-:1:3"),
                Arguments.of("conversation sur le lot", true, "C:-:+10:1:2"),
                Arguments.of("conversation avec soi-même", false, "C:-:+10:1:1"),
                Arguments.of("même demandeur, autre annonce (NULL distincts)", true, "C:+101:-:2:3"),
                Arguments.of("donneur qui n'est pas celui du lot", false, "C:-:+10:2:3"),
                Arguments.of("favori en double", false, "F:2:+100:F:2:+100"));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("cas")
    void la_base_applique_les_invariants(String nom, boolean accepte, String cas) {
        Runnable insertion = () -> executer(cas.split(":"));
        if (accepte) {
            assertThatCode(insertion::run).doesNotThrowAnyException();
        } else {
            assertThatThrownBy(insertion::run).isInstanceOf(DataIntegrityViolationException.class);
        }
    }

    private void executer(String[] p) {
        long id = b + 500 + (System.nanoTime() % 400);
        switch (p[0]) {
            case "A" -> insererAnnonce(id, u(p[1]), ref(p[2]), p[3], benef(p[4]));
            case "L" -> jdbc.update("insert into lot (id, titre, donneur_id, statut, beneficiaire_id, date_creation, "
                    + "date_modification, version) values (?, 'L', ?, ?, ?, current_timestamp, current_timestamp, 0)",
                    id, b + 1, p[1], benef(p[2]));
            case "C" -> jdbc.update(conversation(), id, ref(p[1]), ref(p[2]), u(p[3]), u(p[4]));
            case "F" -> {
                jdbc.update("insert into favori (utilisateur_id, annonce_id, date_ajout) values (?, ?, current_timestamp)", u(p[1]), ref(p[2]));
                jdbc.update("insert into favori (utilisateur_id, annonce_id, date_ajout) values (?, ?, current_timestamp)", u(p[4]), ref(p[5]));
            }
            default -> throw new IllegalArgumentException(p[0]);
        }
    }

    private void insererAnnonce(long id, long auteur, Long lot, String disponibilite, Long beneficiaire) {
        jdbc.update("insert into annonce (id, titre, description, etat, disponibilite, visibilite, departement_code, mode_remise, "
                + "date_publication, date_modification, auteur_id, lot_id, beneficiaire_id, version) "
                + "values (?, 'T', 'D', 'BON', ?, 'VISIBLE', '63', 'MAIN_PROPRE', current_timestamp, current_timestamp, ?, ?, ?, 0)",
                id, disponibilite, auteur, lot, beneficiaire);
    }

    private static String conversation() {
        return "insert into conversation (id, annonce_id, lot_id, donneur_id, demandeur_id, date_creation, date_dernier_message) "
                + "values (?, ?, ?, ?, ?, current_timestamp, current_timestamp)";
    }

    private long u(String numero) {
        return b + Long.parseLong(numero);
    }

    private Long ref(String valeur) {
        return "-".equals(valeur) ? null : b + Long.parseLong(valeur.substring(1));
    }

    private Long benef(String valeur) {
        return "-".equals(valeur) ? null : b + Long.parseLong(valeur);
    }
}
