package fr.donetvous.compte.web;

import java.net.URI;

import jakarta.validation.Valid;

import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import fr.donetvous.commun.http.Liens;
import fr.donetvous.commun.http.TypesMedia;
import fr.donetvous.commun.http.PolitiqueCache;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.compte.application.CompteService;
import fr.donetvous.compte.domaine.Genre;
import fr.donetvous.compte.domaine.Utilisateur;

/** API du compte : inscription, espace personnel (/moi) et profil public. */
@RestController
public class CompteApiController {

    private final CompteService comptes;

    public CompteApiController(CompteService comptes) {
        this.comptes = comptes;
    }

    /** POST /inscription : 201 avec Location vers le profil, 409 si l'email est pris, 422 si invalide. */
    @PostMapping(value = "/inscription", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<EntityModel<ProfilVue>> inscrire(@Valid @RequestBody InscriptionFormulaire corps) {
        Utilisateur membre = comptes.inscrire(corps.commande());
        return ResponseEntity.created(URI.create(Liens.uri("/utilisateurs/{id}", membre.getId())))
                .body(profil(membre).add(Liens.vers("connexion", "/connexion")));
    }

    /** GET /utilisateurs/{id} : profil public, sans l'email ; 404 pour un compte suspendu ou administrateur. */
    @GetMapping(value = "/utilisateurs/{id}", produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<EntityModel<ProfilVue>> profilPublic(@PathVariable Long id, Acteur acteur) {
        return ResponseEntity.ok().cacheControl(PolitiqueCache.publique(acteur, PolitiqueCache.RESSOURCE))
                .body(profil(comptes.profilPublic(id)));
    }

    /** Données du compte connecté : privées, jamais mises en cache (no-store par défaut). */
    @GetMapping(value = "/moi", produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
    public EntityModel<CompteVue> moi(Acteur acteur) {
        return modeleDuCompte(comptes.exiger(acteur.id()), acteur);
    }

    /** PATCH /moi avec {"genre": "FEMME" | "HOMME" | null} : le genre ne sert qu'à l'avatar du bandeau. */
    @PatchMapping(value = "/moi", consumes = {TypesMedia.MERGE_PATCH, MediaType.APPLICATION_JSON_VALUE},
            produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
    public EntityModel<CompteVue> changerGenre(@RequestBody ChangementGenre corps, Acteur acteur) {
        return modeleDuCompte(comptes.changerGenre(acteur.id(), corps.genre()), acteur);
    }

    private static EntityModel<CompteVue> modeleDuCompte(Utilisateur utilisateur, Acteur acteur) {
        EntityModel<CompteVue> modele = EntityModel.of(CompteVue.de(utilisateur));
        modele.add(Liens.vers("self", "/moi"));
        if (acteur.estMembre()) {
            modele.add(Liens.vers("profil", "/utilisateurs/{id}", utilisateur.getId()));
            modele.add(Liens.vers("annonces", "/moi/annonces"));
            modele.add(Liens.vers("lots", "/moi/lots"));
            modele.add(Liens.vers("favoris", "/moi/favoris"));
            modele.add(Liens.vers("recherches", "/moi/recherches"));
            modele.add(Liens.vers("notifications", "/moi/notifications"));
            modele.add(Liens.vers("conversations", "/moi/conversations"));
            modele.add(Liens.vers("publier", "/annonces"));
        }
        if (acteur.estAdmin()) {
            modele.add(Liens.vers("moderation-annonces", "/admin/annonces"));
            modele.add(Liens.vers("moderation-utilisateurs", "/admin/utilisateurs"));
            modele.add(Liens.vers("journal", "/admin/journal"));
        }
        modele.add(Liens.vers("deconnexion", "/deconnexion"));
        return modele;
    }

    public record ChangementGenre(Genre genre) {
    }

    private static EntityModel<ProfilVue> profil(Utilisateur utilisateur) {
        return EntityModel.of(new ProfilVue(utilisateur.getId(), utilisateur.getNomAffiche(), utilisateur.getDateInscription()))
                .add(Liens.vers("self", "/utilisateurs/{id}", utilisateur.getId()))
                .add(Liens.vers("annonces", "/annonces?auteur={id}", utilisateur.getId()));
    }
}
