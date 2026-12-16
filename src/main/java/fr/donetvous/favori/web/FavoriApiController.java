package fr.donetvous.favori.web;

import java.net.URI;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedResourcesAssembler;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

import fr.donetvous.annonce.web.AnnonceAssembleur;
import fr.donetvous.annonce.web.AnnonceVue;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.commun.http.Liens;
import fr.donetvous.commun.http.PolitiqueCache;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.favori.application.FavoriService;
import fr.donetvous.favori.domaine.Favori;

/** Favoris du membre connecté en HAL : /moi/favoris et /moi/favoris/{annonceId}. */
@RestController
public class FavoriApiController {

    private final FavoriService service;
    private final AnnonceAssembleur annonces;
    private final PagedResourcesAssembler<Favori> pages;

    public FavoriApiController(FavoriService service, AnnonceAssembleur annonces, PagedResourcesAssembler<Favori> pages) {
        this.service = service;
        this.annonces = annonces;
        this.pages = pages;
    }

    /** GET /moi/favoris : annonces en favori, en version réduite si elles ne sont plus consultables. */
    @GetMapping(value = "/moi/favoris", produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<PagedModel<EntityModel<AnnonceVue>>> lister(@PageableDefault Pageable pageable, Acteur acteur) {
        PagedModel<EntityModel<AnnonceVue>> modele = pages.toModel(service.lister(acteur, pageable),
                favori -> annonces.modeleCite(favori.getAnnonce(), acteur)
                        .add(Liens.vers("retirer-favori", "/moi/favoris/{id}", favori.getAnnonce().getId())));
        return ResponseEntity.ok().cacheControl(PolitiqueCache.privee()).body(modele);
    }

    /** 204 si l'annonce est en favori, 404 sinon. */
    @GetMapping(value = "/moi/favoris/{annonceId}", produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<Void> estFavori(@PathVariable Long annonceId, Acteur acteur) {
        if (!service.estFavori(acteur, annonceId)) {
            throw new Erreurs.Introuvable("Cette annonce n'est pas dans vos favoris.");
        }
        return ResponseEntity.noContent().build();
    }

    /** Idempotent : 201 à la création, 204 si le favori existait déjà. */
    @PutMapping(value = "/moi/favoris/{annonceId}", produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<Void> ajouter(@PathVariable Long annonceId, Acteur acteur) {
        boolean cree = service.ajouter(acteur, annonceId);
        return cree
                ? ResponseEntity.status(HttpStatus.CREATED).location(URI.create(Liens.uri("/moi/favoris/{id}", annonceId))).build()
                : ResponseEntity.noContent().build();
    }

    /** DELETE /moi/favoris/{annonceId} : 204, même si l'annonce n'était pas en favori. */
    @DeleteMapping(value = "/moi/favoris/{annonceId}", produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<Void> retirer(@PathVariable Long annonceId, Acteur acteur) {
        service.retirer(acteur, annonceId);
        return ResponseEntity.noContent().build();
    }
}
