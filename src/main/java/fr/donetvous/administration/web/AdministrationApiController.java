package fr.donetvous.administration.web;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedResourcesAssembler;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import fr.donetvous.administration.application.ModerationService;
import fr.donetvous.administration.domaine.ActionModeration;
import fr.donetvous.administration.web.AdministrationVues.ActionVue;
import fr.donetvous.administration.web.AdministrationVues.UtilisateurVue;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.Visibilite;
import fr.donetvous.annonce.web.AnnonceAssembleur;
import fr.donetvous.annonce.web.AnnonceVue;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.commun.http.TypesMedia;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.compte.domaine.StatutCompte;
import fr.donetvous.compte.domaine.Utilisateur;

/** API de modération, réservée au rôle ADMIN (règle d'URL et @PreAuthorize du service). */
@RestController
@RequestMapping(value = "/admin", produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
public class AdministrationApiController {

    private final ModerationService moderation;
    private final AnnonceAssembleur annonces;
    private final PagedResourcesAssembler<Utilisateur> pagesUtilisateurs;
    private final PagedResourcesAssembler<Annonce> pagesAnnonces;
    private final PagedResourcesAssembler<ActionModeration> pagesActions;

    public AdministrationApiController(ModerationService moderation, AnnonceAssembleur annonces,
                                       PagedResourcesAssembler<Utilisateur> pagesUtilisateurs,
                                       PagedResourcesAssembler<Annonce> pagesAnnonces,
                                       PagedResourcesAssembler<ActionModeration> pagesActions) {
        this.moderation = moderation;
        this.annonces = annonces;
        this.pagesUtilisateurs = pagesUtilisateurs;
        this.pagesAnnonces = pagesAnnonces;
        this.pagesActions = pagesActions;
    }

    /** GET /admin/utilisateurs?statut : liste paginée des comptes. */
    @GetMapping("/utilisateurs")
    public PagedModel<EntityModel<UtilisateurVue>> utilisateurs(@RequestParam(required = false) StatutCompte statut,
                                                                @PageableDefault Pageable pageable) {
        return pagesUtilisateurs.toModel(moderation.utilisateurs(statut, pageable), AdministrationVues::modele);
    }

    /** GET /admin/utilisateurs/{id} : un compte, pour la modération. */
    @GetMapping("/utilisateurs/{id}")
    public EntityModel<UtilisateurVue> utilisateur(@PathVariable Long id) {
        return AdministrationVues.modele(moderation.utilisateur(id));
    }

    /** Suspension (statut SUSPENDU) ou réactivation (ACTIF), avec un motif obligatoire. */
    @PatchMapping(value = "/utilisateurs/{id}", consumes = {TypesMedia.MERGE_PATCH, MediaType.APPLICATION_JSON_VALUE})
    public EntityModel<UtilisateurVue> changerStatut(@PathVariable Long id, @RequestBody AdministrationVues.ChangementStatut corps,
                                                     Acteur admin) {
        if (corps.statut() == null) {
            throw new Erreurs.Invalide("Indiquez le statut (ACTIF ou SUSPENDU).");
        }
        Utilisateur utilisateur = corps.statut() == StatutCompte.SUSPENDU
                ? moderation.suspendre(admin, id, corps.motif())
                : moderation.reactiver(admin, id, corps.motif());
        return AdministrationVues.modele(utilisateur);
    }

    /** GET /admin/annonces?visibilite : toutes les annonces, masquées comprises. */
    @GetMapping("/annonces")
    public PagedModel<EntityModel<AnnonceVue>> annonces(@RequestParam(required = false) Visibilite visibilite,
                                                        @PageableDefault Pageable pageable, Acteur admin) {
        return pagesAnnonces.toModel(moderation.annonces(visibilite, pageable), a -> annonces.modele(a, admin));
    }

    /** GET /admin/annonces/{id} : une annonce, quel que soit son statut. */
    @GetMapping("/annonces/{id}")
    public EntityModel<AnnonceVue> annonce(@PathVariable Long id, Acteur admin) {
        return annonces.modele(moderation.annonce(id), admin);
    }

    /** Masquage (MASQUEE) ou rétablissement (VISIBLE), avec un motif obligatoire. */
    @PatchMapping(value = "/annonces/{id}", consumes = {TypesMedia.MERGE_PATCH, MediaType.APPLICATION_JSON_VALUE})
    public EntityModel<AnnonceVue> changerVisibilite(@PathVariable Long id,
                                                     @RequestBody AdministrationVues.ChangementVisibilite corps, Acteur admin) {
        if (corps.visibilite() == null) {
            throw new Erreurs.Invalide("Indiquez la visibilité (VISIBLE ou MASQUEE).");
        }
        Annonce annonce = corps.visibilite() == Visibilite.MASQUEE
                ? moderation.masquerAnnonce(admin, id, corps.motif())
                : moderation.reafficherAnnonce(admin, id, corps.motif());
        return annonces.modele(annonce, admin);
    }

    /** GET /admin/journal : actions de modération, les plus récentes d'abord. */
    @GetMapping("/journal")
    public PagedModel<EntityModel<ActionVue>> journal(@PageableDefault(size = 50) Pageable pageable) {
        return pagesActions.toModel(moderation.journal(pageable), AdministrationVues::modele);
    }
}
