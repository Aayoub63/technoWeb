package fr.donetvous.annonce.web;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedResourcesAssembler;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import fr.donetvous.annonce.application.ConsultationAnnonces;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.commun.http.PolitiqueCache;
import fr.donetvous.commun.securite.Acteur;

/** Toutes les annonces du membre connecté, y compris retirées, données ou masquées. */
@RestController
public class MesAnnoncesApiController {

    private final ConsultationAnnonces consultation;
    private final AnnonceAssembleur assembleur;
    private final PagedResourcesAssembler<Annonce> pages;

    public MesAnnoncesApiController(ConsultationAnnonces consultation, AnnonceAssembleur assembleur,
                                    PagedResourcesAssembler<Annonce> pages) {
        this.consultation = consultation;
        this.assembleur = assembleur;
        this.pages = pages;
    }

    /** GET /moi/annonces : toutes les annonces du membre, en no-store. */
    @GetMapping(value = "/moi/annonces", produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<PagedModel<EntityModel<AnnonceVue>>> mesAnnonces(@PageableDefault Pageable pageable, Acteur acteur) {
        PagedModel<EntityModel<AnnonceVue>> modele = pages.toModel(consultation.deLAuteur(acteur, pageable),
                annonce -> assembleur.modele(annonce, acteur));
        return ResponseEntity.ok().cacheControl(PolitiqueCache.privee()).body(modele);
    }
}
