package fr.donetvous.commun.http;

import java.time.Duration;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;

import fr.donetvous.commun.securite.Acteur;

/**
 * Politique de cache, une seule pour toute l'application :
 * - ressource publique demandée par un visiteur : cache partagé autorisé (public, max-age) ;
 * - ressource publique demandée par un utilisateur connecté : cache privé, revalidé ;
 * - données privées : no-store (jamais enregistrées, même par le navigateur).
 */
public final class PolitiqueCache {

    public static final Duration RESSOURCE = Duration.ofSeconds(60);
    public static final Duration COLLECTION = Duration.ofSeconds(30);

    private PolitiqueCache() {
    }

    /** Cache d'une ressource publique : partagé pour un visiteur, privé et revalidé pour un membre. */
    public static CacheControl publique(Acteur acteur, Duration duree) {
        return acteur.estAnonyme()
                ? CacheControl.maxAge(duree).cachePublic()
                : CacheControl.noCache().cachePrivate();
    }

    /** Cache d'une donnée privée : jamais enregistrée. */
    public static CacheControl privee() {
        return CacheControl.noStore();
    }

    /**
     * Page HTML publique : en anonyme elle ne contient ni jeton CSRF ni donnée personnelle,
     * donc elle peut être partagée. Connecté, la page reste en no-store (défaut de Spring Security),
     * car elle contient un jeton CSRF masqué différemment à chaque requête.
     */
    public static void pagePublique(HttpServletResponse reponse, Acteur acteur, Duration duree) {
        if (acteur.estAnonyme()) {
            reponse.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.maxAge(duree).cachePublic().getHeaderValue());
        }
    }
}
