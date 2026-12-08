package fr.donetvous.commun.http;

import org.springframework.hateoas.Link;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Construction des liens hypermédia. L'URL de base vient de la requête courante, donc des
 * en-têtes X-Forwarded-* lorsque l'application est derrière un reverse proxy de confiance.
 */
public final class Liens {

    private Liens() {
    }

    /** Lien HAL absolu vers un chemin de l'application. */
    public static Link vers(String relation, String chemin, Object... variables) {
        return Link.of(uri(chemin, variables), relation);
    }

    /** URI absolue d'un chemin de l'application, en tenant compte du reverse proxy. */
    public static String uri(String chemin, Object... variables) {
        return ServletUriComponentsBuilder.fromCurrentContextPath()
                .path(chemin)
                .buildAndExpand(variables)
                .toUriString();
    }
}
