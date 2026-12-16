package fr.donetvous.recherche.web;

import java.net.URI;

import jakarta.validation.Valid;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedResourcesAssembler;
import org.springframework.hateoas.CollectionModel;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.commun.http.Liens;
import fr.donetvous.commun.http.PolitiqueCache;
import fr.donetvous.commun.http.TypesMedia;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.recherche.application.NotificationService;
import fr.donetvous.recherche.application.RechercheSauvegardeeService;
import fr.donetvous.recherche.domaine.Notification;
import fr.donetvous.recherche.domaine.RechercheSauvegardee;
import fr.donetvous.recherche.web.RechercheVues.NotificationVue;
import fr.donetvous.recherche.web.RechercheVues.RechercheVue;

/** Recherches sauvegardées et notifications du membre connecté (données privées). */
@RestController
@RequestMapping(produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
public class RechercheApiController {

    private final RechercheSauvegardeeService recherches;
    private final NotificationService notifications;
    private final PagedResourcesAssembler<Notification> pages;

    public RechercheApiController(RechercheSauvegardeeService recherches, NotificationService notifications,
                                  PagedResourcesAssembler<Notification> pages) {
        this.recherches = recherches;
        this.notifications = notifications;
        this.pages = pages;
    }

    /** GET /moi/recherches : recherches sauvegardées du membre. */
    @GetMapping("/moi/recherches")
    public ResponseEntity<CollectionModel<EntityModel<RechercheVue>>> lister(Acteur acteur) {
        CollectionModel<EntityModel<RechercheVue>> modele = CollectionModel.of(
                recherches.lister(acteur).stream().map(RechercheVues::modele).toList(),
                Liens.vers("self", "/moi/recherches"));
        return ResponseEntity.ok().cacheControl(PolitiqueCache.privee()).body(modele);
    }

    /** POST /moi/recherches : 201 avec Location ; 422 sans critère, 409 si le nom est déjà pris. */
    @PostMapping(value = "/moi/recherches", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<EntityModel<RechercheVue>> creer(@Valid @RequestBody RechercheVues.RechercheRequete corps, Acteur acteur) {
        RechercheSauvegardee recherche = recherches.creer(acteur, corps.nom(), corps.criteres(), corps.alertes());
        return ResponseEntity.created(URI.create(Liens.uri("/moi/recherches/{id}", recherche.getId())))
                .body(RechercheVues.modele(recherche));
    }

    /** GET /moi/recherches/{id} : 404 si elle appartient à quelqu'un d'autre. */
    @GetMapping("/moi/recherches/{id}")
    public ResponseEntity<EntityModel<RechercheVue>> consulter(@PathVariable Long id, Acteur acteur) {
        return ResponseEntity.ok().cacheControl(PolitiqueCache.privee()).body(RechercheVues.modele(recherches.consulter(acteur, id)));
    }

    /** PUT /moi/recherches/{id} : remplace la recherche. */
    @PutMapping(value = "/moi/recherches/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public EntityModel<RechercheVue> remplacer(@PathVariable Long id, @Valid @RequestBody RechercheVues.RechercheRequete corps,
                                               Acteur acteur) {
        return RechercheVues.modele(recherches.remplacer(acteur, id, corps.nom(), corps.criteres(), corps.alertes()));
    }

    /** Active ou désactive les notifications de cette recherche. */
    @PatchMapping(value = "/moi/recherches/{id}", consumes = {TypesMedia.MERGE_PATCH, MediaType.APPLICATION_JSON_VALUE})
    public EntityModel<RechercheVue> changerAlertes(@PathVariable Long id, @RequestBody RechercheVues.ChangementAlertes corps,
                                                    Acteur acteur) {
        if (corps.notificationsActives() == null) {
            throw new Erreurs.Invalide("Indiquez notificationsActives (true ou false).");
        }
        return RechercheVues.modele(recherches.changerNotifications(acteur, id, corps.notificationsActives()));
    }

    /** DELETE /moi/recherches/{id} : 204. */
    @DeleteMapping("/moi/recherches/{id}")
    public ResponseEntity<Void> supprimer(@PathVariable Long id, Acteur acteur) {
        recherches.supprimer(acteur, id);
        return ResponseEntity.noContent().build();
    }

    /** GET /moi/notifications?nonLues : notifications paginées. */
    @GetMapping("/moi/notifications")
    public ResponseEntity<PagedModel<EntityModel<NotificationVue>>> notifications(
            @RequestParam(defaultValue = "false") boolean nonLues, @PageableDefault Pageable pageable, Acteur acteur) {
        return ResponseEntity.ok().cacheControl(PolitiqueCache.privee())
                .body(pages.toModel(notifications.lister(acteur, nonLues, pageable), RechercheVues::modele));
    }

    /** PATCH /moi/notifications/{id} avec {"lue": true}. */
    @PatchMapping(value = "/moi/notifications/{id}", consumes = {TypesMedia.MERGE_PATCH, MediaType.APPLICATION_JSON_VALUE})
    public EntityModel<NotificationVue> marquerLue(@PathVariable Long id, @RequestBody RechercheVues.ChangementLecture corps,
                                                   Acteur acteur) {
        if (!Boolean.TRUE.equals(corps.lue())) {
            throw new Erreurs.Invalide("Seul le passage à lue=true est possible.");
        }
        return RechercheVues.modele(notifications.marquerLue(acteur, id));
    }

    @PatchMapping(value = "/moi/notifications", consumes = {TypesMedia.MERGE_PATCH, MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<Void> toutMarquerLu(@RequestBody RechercheVues.ChangementLecture corps, Acteur acteur) {
        if (!Boolean.TRUE.equals(corps.lue())) {
            throw new Erreurs.Invalide("Seul le passage à lue=true est possible.");
        }
        notifications.toutMarquerLu(acteur);
        return ResponseEntity.noContent().build();
    }
}
