package fr.donetvous.commun.http;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.web.context.request.WebRequest;

/** Aides pour les réponses GET conditionnelles. */
public final class Reponses {

    private Reponses() {
    }

    /**
     * Pose Cache-Control, puis traite If-None-Match : renvoie vrai si la réponse est un 304.
     * Spring pose aussi l'en-tête ETag (vérifié dans ServletWebRequest#checkNotModified).
     */
    public static boolean nonModifiee(WebRequest requete, HttpServletResponse reponse, String etag, CacheControl cache) {
        reponse.setHeader(HttpHeaders.CACHE_CONTROL, cache.getHeaderValue());
        return requete.checkNotModified(etag);
    }
}
