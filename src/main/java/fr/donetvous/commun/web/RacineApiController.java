package fr.donetvous.commun.web;

import java.util.Map;

import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import fr.donetvous.commun.http.Liens;
import fr.donetvous.commun.http.PolitiqueCache;
import fr.donetvous.commun.securite.Acteur;

/** Point d'entrée de l'API (racine hypermédia) et jeton CSRF pour les clients non navigateurs. */
@RestController
public class RacineApiController {

    /**
     * Racine de l'API : un client n'a besoin de connaître que cette URL, il découvre le
     * reste en suivant les relations (couplage faible par l'hypermédia).
     */
    @GetMapping(value = "/", produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<RepresentationModel<?>> racine(Acteur acteur) {
        RepresentationModel<?> racine = new RepresentationModel<>();
        racine.add(Liens.vers("self", "/"));
        racine.add(Link.of(Liens.uri("/annonces") + "{?q,departement,categorie,etat,modeRemise,motCle*,auteur,disponibles,page,size,sort}", "annonces"));
        racine.add(Liens.vers("lots", "/lots"));
        racine.add(Liens.vers("csrf", "/csrf"));
        if (acteur.estAnonyme()) {
            racine.add(Liens.vers("inscription", "/inscription"));
            racine.add(Liens.vers("connexion", "/connexion"));
        } else {
            racine.add(Liens.vers("moi", "/moi"));
            racine.add(Liens.vers("deconnexion", "/deconnexion"));
        }
        return ResponseEntity.ok().cacheControl(PolitiqueCache.publique(acteur, PolitiqueCache.COLLECTION)).body(racine);
    }

    /**
     * Jeton CSRF pour les clients non navigateurs : à renvoyer dans l'en-tête indiqué pour
     * toute requête qui modifie des données. Il change à la connexion : le relire ensuite.
     */
    @GetMapping(value = "/csrf", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, String>> csrf(CsrfToken jeton) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Map.of("headerName", jeton.getHeaderName(), "parameterName", jeton.getParameterName(),
                        "token", jeton.getToken()));
    }
}
