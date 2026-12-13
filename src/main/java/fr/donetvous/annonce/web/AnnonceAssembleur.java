package fr.donetvous.annonce.web;


import org.springframework.hateoas.EntityModel;
import org.springframework.stereotype.Component;

import fr.donetvous.annonce.application.AnnoncePermissions;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.commun.http.Liens;
import fr.donetvous.commun.securite.Acteur;

/** Construit la représentation d'une annonce et ses liens, selon les droits de l'acteur. */
@Component
public class AnnonceAssembleur {

    private final AnnoncePermissions permissions;

    public AnnonceAssembleur(AnnoncePermissions permissions) {
        this.permissions = permissions;
    }

    /** Représentation d'une annonce ; motif de masquage et bénéficiaire seulement pour les personnes concernées. */
    public AnnonceVue vue(Annonce annonce, Acteur acteur) {
        boolean auteurOuAdmin = annonce.estAuteur(acteur.id()) || acteur.estAdmin();
        boolean concerneParLaReservation = auteurOuAdmin || annonce.estBeneficiaire(acteur.id());
        return new AnnonceVue(
                annonce.getId(), annonce.getTitre(), annonce.getDescription(), annonce.getCategorie(), annonce.getEtat(),
                annonce.getEtat().getLibelle(), annonce.getDisponibilite(), annonce.getVisibilite(),
                auteurOuAdmin ? annonce.getMotifMasquage() : null,
                annonce.getDepartement().getCode(), annonce.getDepartement().getNom(), annonce.getVille(),
                annonce.getModeRemise(), annonce.getMotsCles().stream().sorted().toList(),
                annonce.getDatePublication(), annonce.getDateModification(),
                annonce.getAuteur().getId(), annonce.getAuteur().getNomAffiche(), annonce.getLotId(),
                concerneParLaReservation && annonce.getBeneficiaire() != null ? annonce.getBeneficiaire().getNomAffiche() : null);
    }

    /**
     * Vue d'une annonce citée ailleurs (favori, notification) : si l'acteur ne peut plus la
     * consulter (masquée, retirée, auteur suspendu), seuls son titre et son statut sont montrés.
     */
    public AnnonceVue vueCitee(Annonce annonce, Acteur acteur) {
        if (permissions.peutConsulter(acteur, annonce)) {
            return vue(annonce, acteur);
        }
        return new AnnonceVue(annonce.getId(), annonce.getTitre(), null, annonce.getCategorie(), null, null, annonce.getDisponibilite(),
                annonce.getVisibilite(), null, null, null, null, null, null, null, null, null, null, null, null);
    }

    /** Modèle HAL d'une annonce citée : complet si elle est consultable, réduit sinon. */
    public EntityModel<AnnonceVue> modeleCite(Annonce annonce, Acteur acteur) {
        if (permissions.peutConsulter(acteur, annonce)) {
            return modele(annonce, acteur);
        }
        return EntityModel.of(vueCitee(annonce, acteur));
    }

    /** Modèle HAL d'une annonce, avec les seuls liens d'action permis à l'acteur. */
    public EntityModel<AnnonceVue> modele(Annonce annonce, Acteur acteur) {
        Long id = annonce.getId();
        EntityModel<AnnonceVue> modele = EntityModel.of(vue(annonce, acteur));
        modele.add(Liens.vers("self", "/annonces/{id}", id));
        modele.add(Liens.vers("auteur", "/utilisateurs/{id}", annonce.getAuteur().getId()));
        if (annonce.getLotId() != null) {
            modele.add(Liens.vers("lot", "/lots/{id}", annonce.getLotId()));
        }
        if (permissions.peutModifier(acteur, annonce)) {
            modele.add(Liens.vers("modifier", "/annonces/{id}", id));
        }
        if (permissions.peutMarquerDonnee(acteur, annonce)) {
            modele.add(Liens.vers("donner", "/annonces/{id}", id));
        }
        if (permissions.peutRetirer(acteur, annonce)) {
            modele.add(Liens.vers("retirer", "/annonces/{id}", id));
        }
        if (permissions.peutReserver(acteur, annonce) || permissions.peutAnnulerReservation(acteur, annonce)) {
            modele.add(Liens.vers("reservation", "/annonces/{id}/reservation", id));
        }
        if (permissions.peutContacter(acteur, annonce)) {
            modele.add(Liens.vers("contacter", "/annonces/{id}/conversations", id));
        }
        if (permissions.peutMettreEnFavori(acteur, annonce)) {
            modele.add(Liens.vers("favori", "/moi/favoris/{id}", id));
        }
        if (permissions.peutModerer(acteur)) {
            modele.add(Liens.vers("moderer", "/admin/annonces/{id}", id));
        }
        modele.add(Liens.vers("annonces", "/annonces"));
        return modele;
    }
}
