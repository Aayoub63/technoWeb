package fr.donetvous.lot.web;

import java.net.URI;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedResourcesAssembler;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.commun.http.Etags;
import fr.donetvous.commun.http.Liens;
import fr.donetvous.commun.http.PolitiqueCache;
import fr.donetvous.commun.http.Reponses;
import fr.donetvous.commun.http.TypesMedia;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.lot.application.ConsultationLots;
import fr.donetvous.lot.application.LotService;
import fr.donetvous.lot.domaine.Lot;
import fr.donetvous.lot.domaine.StatutLot;

@RestController
@RequestMapping(produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
public class LotApiController {

    private final ConsultationLots consultation;
    private final LotService service;
    private final LotAssembleur assembleur;
    private final PagedResourcesAssembler<Lot> pages;
    private final Etags etags;

    public LotApiController(ConsultationLots consultation, LotService service, LotAssembleur assembleur,
                            PagedResourcesAssembler<Lot> pages, Etags etags) {
        this.consultation = consultation;
        this.service = service;
        this.assembleur = assembleur;
        this.pages = pages;
        this.etags = etags;
    }

    /** GET /lots : lots publics, paginés. */
    @GetMapping("/lots")
    public ResponseEntity<PagedModel<EntityModel<LotVue>>> lister(@PageableDefault Pageable pageable, Acteur acteur) {
        return ResponseEntity.ok().cacheControl(PolitiqueCache.publique(acteur, PolitiqueCache.COLLECTION))
                .body(pagesAvecContenu(consultation.visibles(pageable), acteur));
    }

    /** GET /moi/lots : lots du membre, en no-store. */
    @GetMapping("/moi/lots")
    public ResponseEntity<PagedModel<EntityModel<LotVue>>> mesLots(@PageableDefault Pageable pageable, Acteur acteur) {
        return ResponseEntity.ok().cacheControl(PolitiqueCache.privee())
                .body(pagesAvecContenu(consultation.duDonneur(acteur, pageable), acteur));
    }

    /** GET /lots/{id} : 200 avec ETag, 304 si inchangé, 404 si invisible. */
    @GetMapping("/lots/{id}")
    public ResponseEntity<EntityModel<LotVue>> consulter(@PathVariable Long id, Acteur acteur,
                                                         WebRequest requete, HttpServletResponse reponse) {
        EntityModel<LotVue> modele = modele(consultation.consulter(acteur, id), acteur);
        if (Reponses.nonModifiee(requete, reponse, etags.de(modele), PolitiqueCache.publique(acteur, PolitiqueCache.RESSOURCE))) {
            return null; // 304 déjà posé par checkNotModified : Spring n'écrit pas de corps.
        }
        return ResponseEntity.ok().body(modele);
    }

    /** POST /lots : 201 avec Location ; 422 si moins de deux annonces, 409 si une annonce ne convient pas. */
    @PostMapping(value = "/lots", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<EntityModel<LotVue>> creer(@Valid @RequestBody LotRequetes.Creation corps, Acteur acteur) {
        Lot lot = service.creer(acteur, corps.titre(), corps.annonces());
        EntityModel<LotVue> modele = modele(consultation.trouver(lot.getId()), acteur);
        return ResponseEntity.created(URI.create(Liens.uri("/lots/{id}", lot.getId()))).eTag(etags.de(modele)).body(modele);
    }

    /** PUT /lots/{id} : nouveau titre ; If-Match obligatoire (428), 412 si périmé. */
    @PutMapping(value = "/lots/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<EntityModel<LotVue>> renommer(@PathVariable Long id, @Valid @RequestBody LotRequetes.Titre corps,
                                                        Acteur acteur, WebRequest requete) {
        Lot actuel = verifierPrecondition(id, acteur, requete);
        service.renommer(acteur, id, corps.titre(), actuel.getVersion());
        return reponse(id, acteur);
    }

    /** Passage à DONNE : le lot et toutes ses annonces, dans une seule transaction. */
    @PatchMapping(value = "/lots/{id}", consumes = {TypesMedia.MERGE_PATCH, MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<EntityModel<LotVue>> donner(@PathVariable Long id, @RequestBody LotRequetes.ChangementStatut corps,
                                                      Acteur acteur, WebRequest requete) {
        if (corps.statut() != StatutLot.DONNE) {
            throw new Erreurs.Invalide("Seul le passage à DONNE se fait ici ; la réservation a sa propre ressource.");
        }
        Lot actuel = verifierPrecondition(id, acteur, requete);
        service.marquerDonne(acteur, id, actuel.getVersion());
        return reponse(id, acteur);
    }

    /** Dissolution : le lot passe à DISSOUS et garde un instantané de sa composition. */
    @DeleteMapping("/lots/{id}")
    public ResponseEntity<Void> dissoudre(@PathVariable Long id, Acteur acteur, WebRequest requete) {
        Lot actuel = verifierPrecondition(id, acteur, requete);
        service.dissoudre(acteur, id, actuel.getVersion());
        return ResponseEntity.noContent().build();
    }

    /** PUT /lots/{id}/annonces/{annonceId} : ajoute l'annonce au lot (204). */
    @PutMapping("/lots/{id}/annonces/{annonceId}")
    public ResponseEntity<Void> ajouter(@PathVariable Long id, @PathVariable Long annonceId, Acteur acteur) {
        service.ajouterAnnonce(acteur, id, annonceId);
        return ResponseEntity.noContent().build();
    }

    /** DELETE /lots/{id}/annonces/{annonceId} : sort l'annonce du lot (204, ou 409 sous deux annonces). */
    @DeleteMapping("/lots/{id}/annonces/{annonceId}")
    public ResponseEntity<Void> retirer(@PathVariable Long id, @PathVariable Long annonceId, Acteur acteur) {
        service.retirerAnnonce(acteur, id, annonceId);
        return ResponseEntity.noContent().build();
    }

    private Lot verifierPrecondition(Long id, Acteur acteur, WebRequest requete) {
        Lot actuel = service.verifierDonneur(acteur, id);
        etags.exigerIfMatch(requete, etags.de(modele(actuel, acteur)));
        return actuel;
    }

    private ResponseEntity<EntityModel<LotVue>> reponse(Long id, Acteur acteur) {
        EntityModel<LotVue> modele = modele(consultation.trouver(id), acteur);
        return ResponseEntity.ok().eTag(etags.de(modele)).body(modele);
    }

    private PagedModel<EntityModel<LotVue>> pagesAvecContenu(Page<Lot> page, Acteur acteur) {
        Map<Long, List<Annonce>> contenus = consultation.annoncesDe(page);
        return pages.toModel(page, lot -> assembleur.modele(lot, contenus.get(lot.getId()), acteur));
    }

    private EntityModel<LotVue> modele(Lot lot, Acteur acteur) {
        return assembleur.modele(lot, consultation.annoncesDe(lot), acteur);
    }
}
