package fr.donetvous;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import fr.donetvous.administration.domaine.JournalModeration;

/** Règles d'architecture vérifiées à chaque build, plutôt que simplement décrites. */
@AnalyzeClasses(packages = "fr.donetvous", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule pas_de_cycle_entre_modules = slices()
            .matching("fr.donetvous.(*)..")
            .should().beFreeOfCycles();

    @ArchTest
    static final ArchRule les_controleurs_n_accedent_pas_aux_repositories = noClasses()
            .that().resideInAPackage("..web..")
            .should().dependOnClassesThat().haveSimpleNameEndingWith("Repository")
            .orShould().dependOnClassesThat().haveSimpleName("JournalModeration");

    @ArchTest
    static final ArchRule le_module_annonce_ignore_les_lots_et_les_recherches = noClasses()
            .that().resideInAPackage("fr.donetvous.annonce..")
            .should().dependOnClassesThat().resideInAnyPackage("fr.donetvous.lot..", "fr.donetvous.recherche..",
                    "fr.donetvous.messagerie..", "fr.donetvous.reservation..");

    @ArchTest
    static final ArchRule un_module_n_utilise_pas_les_repositories_des_autres = noClasses()
            .that().resideInAnyPackage("fr.donetvous.lot..", "fr.donetvous.favori..", "fr.donetvous.recherche..",
                    "fr.donetvous.messagerie..", "fr.donetvous.reservation..", "fr.donetvous.administration..")
            .should().dependOnClassesThat().haveSimpleName("AnnonceRepository")
            .orShould().dependOnClassesThat().haveSimpleName("UtilisateurRepository");

    @ArchTest
    static final ArchRule le_journal_de_moderation_est_en_ajout_seul = methods()
            .that().areDeclaredIn(JournalModeration.class)
            .should().haveNameMatching("save|find.*");

    @ArchTest
    static final ArchRule les_services_ne_lisent_pas_le_contexte_de_securite = noClasses()
            .that().resideInAPackage("..application..")
            .should().dependOnClassesThat().haveFullyQualifiedName("org.springframework.security.core.context.SecurityContextHolder");
}
