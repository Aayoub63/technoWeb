package fr.donetvous.annonce.web;

import java.net.URI;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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

import fr.donetvous.annonce.application.AnnonceService;
import fr.donetvous.annonce.application.ConsultationAnnonces;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.Disponibilite;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.commun.http.Etags;
import fr.donetvous.commun.http.Liens;
import fr.donetvous.commun.http.PolitiqueCache;
import fr.donetvous.commun.http.Reponses;
import fr.donetvous.commun.http.TypesMedia;
import fr.donetvous.commun.securite.Acteur;

/** Représentation HAL des annonces. Mêmes URL que {@link AnnoncePageController}. */
@RestController
@RequestMapping(value = "/annonces", produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
public class AnnonceApiController {

    private final ConsultationAnnonces consultation;
    private final AnnonceService service;
    private final AnnonceAssembleur assembleur;
    private final PagedResourcesAssembler<Annonce> pages;
    private final Etags etags;

    public AnnonceApiController(ConsultationAnnonces consultation, AnnonceService service, AnnonceAssembleur assembleur,
                                PagedResourcesAssembler<Annonce> pages, Etags etags) {
        this.consultation = consultation;
        this.service = service;
        this.assembleur = assembleur;
        this.pages = pages;
        this.etags = etags;
    }

    /** GET /annonces : recherche paginée en HAL, avec les filtres de {@link FiltresAnnonces}. */
    @GetMapping
    public ResponseEntity<PagedModel<EntityModel<AnnonceVue>>> rechercher(
            FiltresAnnonces filtres, @PageableDefault(sort = "datePublication", direction = Sort.Direction.DESC) Pageable pageable,
            Acteur acteur) {
        PagedModel<EntityModel<AnnonceVue>> modele = pages.toModel(consultation.rechercher(filtres.criteres(), pageable),
                annonce -> assembleur.modele(annonce, acteur));
        if (acteur.estMembre()) {
            modele.add(Liens.vers("sauvegarder", "/moi/recherches"));
        }
        return ResponseEntity.ok().cacheControl(PolitiqueCache.publique(acteur, PolitiqueCache.COLLECTION)).body(modele);
    }

    /** GET /annonces/{id} : 200 avec ETag, 304 si inchangée, 404 si invisible, 410 si retirée. */
    @GetMapping("/{id}")
    public ResponseEntity<EntityModel<AnnonceVue>> consulter(@PathVariable Long id, Acteur acteur,
                                                             WebRequest requete, HttpServletResponse reponse) {
        EntityModel<AnnonceVue> modele = assembleur.modele(consultation.consulter(acteur, id), acteur);
        if (Reponses.nonModifiee(requete, reponse, etags.de(modele), PolitiqueCache.publique(acteur, PolitiqueCache.RESSOURCE))) {
            return null; // 304 déjà posé par checkNotModified : Spring n'écrit pas de corps.
        }
        return ResponseEntity.ok().body(modele);
    }

    /** POST /annonces : 201 avec Location et ETag, 422 si le contenu est invalide. */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<EntityModel<AnnonceVue>> publier(@Valid @RequestBody AnnonceRequete corps, Acteur acteur) {
        Annonce annonce = service.publier(acteur, corps.contenu());
        EntityModel<AnnonceVue> modele = assembleur.modele(annonce, acteur);
        return ResponseEntity.created(URI.create(Liens.uri("/annonces/{id}", annonce.getId())))
                .eTag(etags.de(modele))
                .body(modele);
    }

    /** PUT /annonces/{id} : remplacement complet ; If-Match obligatoire (428), 412 si l'ETag est périmé. */
    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<EntityModel<AnnonceVue>> remplacer(@PathVariable Long id, @Valid @RequestBody AnnonceRequete corps,
                                                             Acteur acteur, WebRequest requete) {
        Annonce actuelle = verifierPrecondition(id, acteur, requete);
        EntityModel<AnnonceVue> modele = assembleur.modele(service.modifier(acteur, id, corps.contenu(), actuelle.getVersion()), acteur);
        return ResponseEntity.ok().eTag(etags.de(modele)).body(modele);
    }

    /** Changement d'état partiel (merge-patch) : seul le passage à DONNEE est accepté. */
    @PatchMapping(value = "/{id}", consumes = {TypesMedia.MERGE_PATCH, MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<EntityModel<AnnonceVue>> changerDisponibilite(@PathVariable Long id, @RequestBody ChangementDisponibilite corps,
                                                                        Acteur acteur, WebRequest requete) {
        if (corps.disponibilite() != Disponibilite.DONNEE) {
            throw new Erreurs.Invalide("Seul le passage à DONNEE se fait ici ; la réservation a sa propre ressource.");
        }
        Annonce actuelle = verifierPrecondition(id, acteur, requete);
        EntityModel<AnnonceVue> modele = assembleur.modele(service.marquerDonnee(acteur, id, actuelle.getVersion()), acteur);
        return ResponseEntity.ok().eTag(etags.de(modele)).body(modele);
    }

    /** Retrait logique : l'annonce passe à RETIREE ; un GET renverra ensuite 410 aux autres. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> retirer(@PathVariable Long id, Acteur acteur, WebRequest requete) {
        Annonce actuelle = verifierPrecondition(id, acteur, requete);
        service.retirer(acteur, id, actuelle.getVersion());
        return ResponseEntity.noContent().build();
    }

    private Annonce verifierPrecondition(Long id, Acteur acteur, WebRequest requete) {
        Annonce actuelle = service.pourModification(acteur, id);
        etags.exigerIfMatch(requete, etags.de(assembleur.modele(actuelle, acteur)));
        return actuelle;
    }

    public record ChangementDisponibilite(Disponibilite disponibilite) {
    }
}
