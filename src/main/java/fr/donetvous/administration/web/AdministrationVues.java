package fr.donetvous.administration.web;

import java.time.Instant;

import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.core.Relation;

import fr.donetvous.administration.domaine.ActionModeration;
import fr.donetvous.annonce.domaine.Visibilite;
import fr.donetvous.commun.http.Liens;
import fr.donetvous.commun.securite.Role;
import fr.donetvous.compte.domaine.StatutCompte;
import fr.donetvous.compte.domaine.Utilisateur;

public final class AdministrationVues {

    private AdministrationVues() {
    }

    @Relation(itemRelation = "utilisateur", collectionRelation = "utilisateurs")
    public record UtilisateurVue(Long id, String email, String nomAffiche, Role role, StatutCompte statut, Instant dateInscription) {
    }

    @Relation(itemRelation = "action", collectionRelation = "actions")
    public record ActionVue(Long id, String admin, ActionModeration.Type type, ActionModeration.Cible cible, Long cibleId,
                            String motif, Instant date) {
    }

    public record ChangementStatut(StatutCompte statut, String motif) {
    }

    public record ChangementVisibilite(Visibilite visibilite, String motif) {
    }

    /** Représentation d'un compte pour l'administration (l'email y figure). */
    public static UtilisateurVue vue(Utilisateur utilisateur) {
        return new UtilisateurVue(utilisateur.getId(), utilisateur.getEmail(), utilisateur.getNomAffiche(),
                utilisateur.getRole(), utilisateur.getStatut(), utilisateur.getDateInscription());
    }

    /** Modèle HAL d'un compte, avec le lien vers ses annonces. */
    public static EntityModel<UtilisateurVue> modele(Utilisateur utilisateur) {
        return EntityModel.of(vue(utilisateur))
                .add(Liens.vers("self", "/admin/utilisateurs/{id}", utilisateur.getId()))
                .add(Liens.vers("annonces", "/annonces?auteur={id}", utilisateur.getId()));
    }

    /** Représentation d'une entrée du journal de modération. */
    public static ActionVue vue(ActionModeration action) {
        return new ActionVue(action.getId(), action.getAdmin().getNomAffiche(), action.getType(), action.getCibleType(),
                action.getCibleId(), action.getMotif(), action.getDateAction());
    }

    /** Modèle HAL d'une entrée du journal, avec le lien vers sa cible. */
    public static EntityModel<ActionVue> modele(ActionModeration action) {
        String cible = action.getCibleType() == ActionModeration.Cible.ANNONCE ? "/admin/annonces/{id}" : "/admin/utilisateurs/{id}";
        return EntityModel.of(vue(action)).add(Liens.vers("cible", cible, action.getCibleId()));
    }
}
