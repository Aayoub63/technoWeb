package fr.donetvous.annonce.domaine;

import static fr.donetvous.support.Fabrique.annonce;
import static fr.donetvous.support.Fabrique.membre;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import fr.donetvous.commun.erreur.Erreurs;

class CriteresRechercheTest {

    private final Annonce velo = annonce(1, membre(1), "Vélo de ville", "63", Etat.BON, ModeRemise.MAIN_PROPRE, "velo", "sport");

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', nullValues = "-", textBlock = """
            aucun critère sauf le département        | -     | 63 | -        | -              | -     | true
            mauvais département                      | -     | 75 | -        | -              | -     | false
            texte dans le titre, casse ignorée       | VILLE | -  | -        | -              | -     | true
            texte absent                             | table | -  | -        | -              | -     | false
            mot-clé avec accent et majuscule         | -     | -  | -        | -              | Vélo  | true
            mot-clé absent                           | -     | -  | -        | -              | livre | false
            état différent                           | -     | -  | NEUF     | -              | -     | false
            mode de remise différent                 | -     | -  | -        | ENVOI_POSSIBLE | -     | false
            tous les critères compatibles            | vélo  | 63 | BON      | MAIN_PROPRE    | sport | true
            """)
    void les_criteres_se_combinent_par_un_et(String cas, String texte, String departement, Etat etat, ModeRemise mode,
                                             String motCle, boolean attendu) {
        CriteresRecherche criteres = CriteresRecherche.de(texte, departement, null, etat, mode, motCle == null ? List.of() : List.of(motCle));

        assertThat(criteres.correspond(velo)).isEqualTo(attendu);
    }

    @Test
    void un_seul_mot_cle_commun_suffit() {
        assertThat(CriteresRecherche.de(null, null, null, null, null, List.of("livre", "sport")).correspond(velo)).isTrue();
    }

    @Test
    void une_recherche_sans_critere_est_vide() {
        assertThat(CriteresRecherche.aucun().estVide()).isTrue();
        assertThat(CriteresRecherche.de("  ", "", null, null, null, List.of()).estVide()).isTrue();
    }

    @Test
    void les_mots_cles_sont_normalises_et_limites() {
        assertThat(MotsCles.normaliser(List.of("Vélo, SPORT", "  Été  indien "))).containsExactly("ete indien", "sport", "velo");
        assertThatThrownBy(() -> MotsCles.normaliser(Set.of("a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k")))
                .isInstanceOf(Erreurs.Invalide.class);
        assertThatThrownBy(() -> MotsCles.normaliser(List.of("x".repeat(31)))).isInstanceOf(Erreurs.Invalide.class);
    }
}
