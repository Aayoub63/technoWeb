package fr.donetvous.lot.web;

import java.util.List;

import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.commun.http.Liens;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.lot.application.LotPermissions;
import fr.donetvous.lot.domaine.Lot;

@Component
public class LotAssembleur {

    private final LotPermissions permissions;

    public LotAssembleur(LotPermissions permissions) {
        this.permissions = permissions;
    }

    /** Représentation d'un lot ; le bénéficiaire n'est montré qu'aux personnes concernées. */
    public LotVue vue(Lot lot, List<Annonce> annonces, Acteur acteur) {
        boolean concerne = lot.estDonneur(acteur.id()) || lot.estBeneficiaire(acteur.id()) || acteur.estAdmin();
        return new LotVue(lot.getId(), lot.getTitre(), lot.getStatut(), lot.getStatut().getLibelle(),
                lot.getDonneur().getId(), lot.getDonneur().getNomAffiche(), lot.getDateCreation(),
                concerne && lot.getBeneficiaire() != null ? lot.getBeneficiaire().getNomAffiche() : null,
                annonces.stream().map(a -> new LotVue.ElementLot(a.getId(), a.getTitre(), a.getCategorie(), a.getEtat().getLibelle(),
                        a.getDisponibilite())).toList(),
                lot.getCompositionDissoute());
    }

    /** Modèle HAL d'un lot, avec un lien par annonce et les seuls liens d'action permis. */
    public EntityModel<LotVue> modele(Lot lot, List<Annonce> annonces, Acteur acteur) {
        Long id = lot.getId();
        EntityModel<LotVue> modele = EntityModel.of(vue(lot, annonces, acteur));
        modele.add(Liens.vers("self", "/lots/{id}", id));
        modele.add(Liens.vers("donneur", "/utilisateurs/{id}", lot.getDonneur().getId()));
        annonces.forEach(annonce -> modele.add(Liens.vers("annonce", "/annonces/{id}", annonce.getId())));
        if (permissions.peutRenommer(acteur, lot)) {
            modele.add(Liens.vers("modifier", "/lots/{id}", id));
        }
        if (permissions.peutDonner(acteur, lot)) {
            modele.add(Liens.vers("donner", "/lots/{id}", id));
        }
        if (permissions.peutComposer(acteur, lot)) {
            modele.add(Liens.vers("dissoudre", "/lots/{id}", id));
            modele.add(lienComposition(id));
        }
        if (permissions.peutReserver(acteur, lot) || permissions.peutAnnulerReservation(acteur, lot)) {
            modele.add(Liens.vers("reservation", "/lots/{id}/reservation", id));
        }
        if (permissions.peutContacter(acteur, lot, annonces)) {
            modele.add(Liens.vers("contacter", "/lots/{id}/conversations", id));
        }
        modele.add(Liens.vers("lots", "/lots"));
        return modele;
    }

    /** Ressource de composition : PUT ou DELETE sur /lots/{id}/annonces/{annonceId}. */
    private static Link lienComposition(Long id) {
        return Link.of(Liens.uri("/lots/{id}/annonces", id) + "/{annonceId}", "composition");
    }
}
