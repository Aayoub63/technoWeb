package fr.donetvous.annonce.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;

import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.Categorie;
import fr.donetvous.annonce.domaine.ContenuAnnonce;
import fr.donetvous.annonce.domaine.CriteresRecherche;
import fr.donetvous.annonce.domaine.Etat;
import fr.donetvous.annonce.domaine.ModeRemise;
import fr.donetvous.support.Jeu.Personne;
import fr.donetvous.support.TestIntegration;

/**
 * Les notifications utilisent la version en mémoire des critères, la recherche la version SQL :
 * ce test vérifie qu'elles donnent exactement les mêmes résultats sur les mêmes annonces.
 */
class RechercheCoherenceTest extends TestIntegration {

    @Autowired
    private ConsultationAnnonces consultation;
    @Autowired
    private AnnonceService annonces;

    static Stream<Arguments> criteres() {
        return Stream.of(
                Arguments.of(null, "63", null, null, null, List.<String>of()),
                Arguments.of("chaise", null, null, null, null, List.of()),
                Arguments.of(null, null, Categorie.MOBILIER, null, null, List.of()),
                Arguments.of(null, null, null, Etat.NEUF, null, List.of()),
                Arguments.of(null, null, null, null, ModeRemise.ENVOI_POSSIBLE, List.of()),
                Arguments.of(null, null, null, null, null, List.of("bois")),
                Arguments.of(null, null, null, null, null, List.of("Métal", "absent")),
                Arguments.of("CHAISE", "75", Categorie.MOBILIER, Etat.BON, ModeRemise.MAIN_PROPRE, List.of("bois")));
    }

    @ParameterizedTest
    @MethodSource("criteres")
    void la_recherche_sql_et_la_correspondance_en_memoire_sont_identiques(String texte, String departement, Categorie categorie,
                                                                           Etat etat,
                                                                           ModeRemise mode, List<String> motsCles) {
        Personne auteur = jeu.membre();
        List<Annonce> jeuDAnnonces = List.of(
                publier(auteur, "Chaise en bois", "63", Categorie.MOBILIER, Etat.BON, ModeRemise.MAIN_PROPRE, "bois", "meuble"),
                publier(auteur, "Chaise pliante", "75", Categorie.MOBILIER, Etat.BON, ModeRemise.MAIN_PROPRE, "bois"),
                publier(auteur, "Lampe", "75", Categorie.DECORATION, Etat.NEUF, ModeRemise.ENVOI_POSSIBLE, "metal"),
                publier(auteur, "Table 100% chêne", "63", Categorie.AUTRE, Etat.USAGE, ModeRemise.ENVOI_POSSIBLE, "bois"));
        CriteresRecherche criteres = new CriteresRecherche(texte, departement, categorie, etat, mode, Set.copyOf(motsCles), auteur.id(), false);

        Set<Long> parSql = consultation.rechercher(criteres, Pageable.unpaged()).stream().map(Annonce::getId).collect(Collectors.toSet());
        Set<Long> enMemoire = jeuDAnnonces.stream().filter(criteres::correspond).map(Annonce::getId).collect(Collectors.toSet());

        assertThat(parSql).isEqualTo(enMemoire);
    }

    private Annonce publier(Personne auteur, String titre, String departement, Categorie categorie, Etat etat, ModeRemise mode,
                            String... motsCles) {
        return annonces.publier(auteur.acteur(), new ContenuAnnonce(titre, "Description", categorie, etat,
                departement, null, mode, Set.of(motsCles)));
    }
}
