package fr.donetvous.support;

import java.util.Set;
import java.util.UUID;

import org.springframework.boot.test.context.TestComponent;

import fr.donetvous.annonce.application.AnnonceService;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.Categorie;
import fr.donetvous.annonce.domaine.ContenuAnnonce;
import fr.donetvous.annonce.domaine.Etat;
import fr.donetvous.annonce.domaine.ModeRemise;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.commun.securite.UtilisateurConnecte;
import fr.donetvous.compte.application.CompteService;
import fr.donetvous.compte.domaine.Utilisateur;
import fr.donetvous.compte.domaine.UtilisateurRepository;

/**
 * Jeu de données des tests d'intégration. Tout passe par les services, donc par les règles
 * métier ; chaque appel crée des comptes aux emails uniques, ce qui rend les tests indépendants.
 */
@TestComponent
public class Jeu {

    public static final String MOT_DE_PASSE = "mot-de-passe-de-test";

    private final CompteService comptes;
    private final AnnonceService annonces;
    private final UtilisateurRepository utilisateurs;

    public Jeu(CompteService comptes, AnnonceService annonces, UtilisateurRepository utilisateurs) {
        this.comptes = comptes;
        this.annonces = annonces;
        this.utilisateurs = utilisateurs;
    }

    public Personne membre() {
        String email = "membre-" + UUID.randomUUID() + "@test.fr";
        return personne(comptes.inscrire(new CompteService.Inscription(email, "Membre", MOT_DE_PASSE, null)));
    }

    public Personne admin() {
        String email = "admin-" + UUID.randomUUID() + "@test.fr";
        comptes.creerAdministrateurSiAbsent(email, MOT_DE_PASSE);
        return personne(utilisateurs.findByEmail(email).orElseThrow());
    }

    public Annonce annonce(Personne auteur, String departement, String... motsCles) {
        return annonces.publier(auteur.acteur(), contenu("Objet " + UUID.randomUUID(), departement, motsCles));
    }

    public static ContenuAnnonce contenu(String titre, String departement, String... motsCles) {
        return new ContenuAnnonce(titre, "Une description.", Categorie.AUTRE, Etat.BON, departement, "Ville", ModeRemise.MAIN_PROPRE,
                Set.of(motsCles));
    }

    /** Un mot-clé propre au test, pour ne pas voir les annonces des autres tests. */
    public static String motCleUnique() {
        return "mc" + UUID.randomUUID().toString().substring(0, 8);
    }

    private static Personne personne(Utilisateur u) {
        UtilisateurConnecte principal = new UtilisateurConnecte(u.getId(), u.getEmail(), u.getNomAffiche(), u.getRole(),
                u.estActif(), u.getMotDePasseHash());
        return new Personne(u.getId(), u.getEmail(), new Acteur(u.getId(), u.getRole()), principal);
    }

    public record Personne(Long id, String email, Acteur acteur, UtilisateurConnecte principal) {
    }
}
