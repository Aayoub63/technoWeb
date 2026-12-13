package fr.donetvous.annonce.application;

import static fr.donetvous.support.Fabrique.MAINTENANT;
import static fr.donetvous.support.Fabrique.annonce;
import static fr.donetvous.support.Fabrique.membre;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.commun.securite.Role;
import fr.donetvous.compte.domaine.Utilisateur;

/** Les permissions décident à la fois des autorisations et des liens hypermédia proposés. */
class AnnoncePermissionsTest {

    private final AnnoncePermissions permissions = new AnnoncePermissions();
    private final Utilisateur alice = membre(1);
    private final Acteur auteur = new Acteur(1L, Role.MEMBRE);
    private final Acteur autreMembre = new Acteur(2L, Role.MEMBRE);
    private final Acteur admin = new Acteur(3L, Role.ADMIN);

    @Test
    void seul_l_auteur_modifie_retire_donne_et_reserve() {
        Annonce annonce = annonce(10, alice);

        assertThat(permissions.peutModifier(auteur, annonce)).isTrue();
        assertThat(permissions.peutReserver(auteur, annonce)).isTrue();
        for (Acteur autre : new Acteur[] {autreMembre, admin, Acteur.ANONYME}) {
            assertThat(permissions.peutModifier(autre, annonce)).isFalse();
            assertThat(permissions.peutRetirer(autre, annonce)).isFalse();
            assertThat(permissions.peutMarquerDonnee(autre, annonce)).isFalse();
            assertThat(permissions.peutReserver(autre, annonce)).isFalse();
        }
    }

    @Test
    void seul_un_autre_membre_peut_contacter_et_mettre_en_favori() {
        Annonce annonce = annonce(10, alice);

        assertThat(permissions.peutContacter(autreMembre, annonce)).isTrue();
        assertThat(permissions.peutMettreEnFavori(autreMembre, annonce)).isTrue();
        assertThat(permissions.peutContacter(auteur, annonce)).isFalse();
        assertThat(permissions.peutMettreEnFavori(auteur, annonce)).isFalse();
        assertThat(permissions.peutContacter(admin, annonce)).as("un administrateur n'est pas un membre").isFalse();
        assertThat(permissions.peutContacter(Acteur.ANONYME, annonce)).isFalse();
    }

    @Test
    void l_administrateur_modere_mais_ne_modifie_pas() {
        Annonce annonce = annonce(10, alice);

        assertThat(permissions.peutModerer(admin)).isTrue();
        assertThat(permissions.peutModerer(autreMembre)).isFalse();
        assertThat(permissions.peutModifier(admin, annonce)).isFalse();
    }

    @Test
    void une_annonce_masquee_reste_visible_de_son_auteur_et_de_l_admin_seulement() {
        Annonce annonce = annonce(10, alice);
        annonce.masquer("motif", MAINTENANT);

        assertThat(permissions.peutConsulter(auteur, annonce)).isTrue();
        assertThat(permissions.peutConsulter(admin, annonce)).isTrue();
        assertThat(permissions.peutConsulter(autreMembre, annonce)).isFalse();
        assertThat(permissions.peutConsulter(Acteur.ANONYME, annonce)).isFalse();
        assertThat(permissions.peutRetirer(auteur, annonce)).isTrue();
        assertThat(permissions.peutModifier(auteur, annonce)).isFalse();
    }

    @Test
    void le_beneficiaire_peut_annuler_la_reservation() {
        Annonce annonce = annonce(10, alice);
        annonce.reserverPour(membre(2), MAINTENANT);

        assertThat(permissions.peutAnnulerReservation(autreMembre, annonce)).isTrue();
        assertThat(permissions.peutAnnulerReservation(auteur, annonce)).isTrue();
        assertThat(permissions.peutAnnulerReservation(new Acteur(9L, Role.MEMBRE), annonce)).isFalse();
    }
}
