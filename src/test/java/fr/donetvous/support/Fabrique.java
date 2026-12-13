package fr.donetvous.support;

import java.time.Instant;
import java.util.Set;

import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.ReflectionUtils;

import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.Categorie;
import fr.donetvous.annonce.domaine.ContenuAnnonce;
import fr.donetvous.annonce.domaine.Departement;
import fr.donetvous.annonce.domaine.Etat;
import fr.donetvous.annonce.domaine.ModeRemise;
import fr.donetvous.compte.domaine.Utilisateur;

/** Objets du domaine pour les tests unitaires, sans base de données. */
public final class Fabrique {

    public static final Instant MAINTENANT = Instant.parse("2026-11-01T10:00:00Z");

    private Fabrique() {
    }

    public static Utilisateur membre(long id) {
        Utilisateur utilisateur = Utilisateur.membre("m" + id + "@test.fr", "Membre " + id, "hash", null, MAINTENANT);
        ReflectionTestUtils.setField(utilisateur, "id", id);
        return utilisateur;
    }

    public static Departement departement(String code) {
        try {
            var constructeur = ReflectionUtils.accessibleConstructor(Departement.class);
            Departement departement = constructeur.newInstance();
            ReflectionTestUtils.setField(departement, "code", code);
            ReflectionTestUtils.setField(departement, "nom", "Département " + code);
            return departement;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public static Annonce annonce(long id, Utilisateur auteur, String titre, String departement, Etat etat,
                                  ModeRemise mode, String... motsCles) {
        Annonce annonce = Annonce.publier(auteur, new ContenuAnnonce(titre, "Description de " + titre, Categorie.AUTRE, etat, departement,
                null, mode, Set.of(motsCles)), departement(departement), MAINTENANT);
        ReflectionTestUtils.setField(annonce, "id", id);
        return annonce;
    }

    public static Annonce annonce(long id, Utilisateur auteur) {
        return annonce(id, auteur, "Vélo", "63", Etat.BON, ModeRemise.MAIN_PROPRE, "velo");
    }
}
