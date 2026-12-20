package fr.donetvous.commun.securite;

import java.io.IOException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.accept.HeaderContentNegotiationStrategy;

import tools.jackson.databind.json.JsonMapper;

/**
 * Réponses de sécurité négociées : un navigateur (Accept: text/html) est redirigé,
 * un client API reçoit un code HTTP et un corps application/problem+json.
 */
public final class ReponsesSecurite {

    public static final String PAGE_CONNEXION = "/connexion";
    public static final String PAGE_INSCRIPTION = "/inscription";
    static final String PARAMETRE_EMAIL = "email";

    /** Pages vers lesquelles on peut revenir après la connexion : jamais une URL fournie telle quelle (redirection ouverte). */
    private static final Pattern RETOUR_AUTORISE = Pattern.compile("/(annonces|lots)/\\d+");

    private final RequestMatcher navigateur;
    private final RequestCache requestCache;
    private final LimiteurConnexions limiteur;
    private final JsonMapper json;

    public ReponsesSecurite(RequestCache requestCache, LimiteurConnexions limiteur, JsonMapper json) {
        MediaTypeRequestMatcher html = new MediaTypeRequestMatcher(new HeaderContentNegotiationStrategy(), MediaType.TEXT_HTML);
        html.setIgnoredMediaTypes(Set.of(MediaType.ALL));
        this.navigateur = html;
        this.requestCache = requestCache;
        this.limiteur = limiteur;
        this.json = json;
    }

    public RequestMatcher navigateur() {
        return navigateur;
    }

    /** Sans session : redirection vers la connexion (HTML) ou 401 en problem+json (API). */
    public AuthenticationEntryPoint pointEntree() {
        LoginUrlAuthenticationEntryPoint redirection = new LoginUrlAuthenticationEntryPoint(PAGE_CONNEXION);
        return (requete, reponse, exception) -> {
            if (navigateur.matches(requete)) {
                requestCache.saveRequest(requete, reponse);
                redirection.commence(requete, reponse, exception);
            } else {
                // La RFC 9110 impose un défi avec un 401 ; il n'existe pas de schéma standard
                // pour une session par cookie, d'où ce schéma explicite, ignoré par les navigateurs.
                reponse.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Session realm=\"donetvous\", connexion=\"" + PAGE_CONNEXION + "\"");
                ecrireProbleme(reponse, HttpStatus.UNAUTHORIZED, "Authentification requise.");
            }
        };
    }

    /** Accès refusé : page 403 (HTML) ou 403 en problem+json (API). */
    public AccessDeniedHandler accesRefuse() {
        return (requete, reponse, exception) -> {
            if (navigateur.matches(requete)) {
                reponse.sendError(HttpStatus.FORBIDDEN.value());
            } else {
                ecrireProbleme(reponse, HttpStatus.FORBIDDEN, "Accès refusé.");
            }
        };
    }

    /** Connexion réussie : retour à l'annonce ou au lot d'origine, ou à la page demandée (HTML) ; 204 (API). */
    public AuthenticationSuccessHandler succesConnexion() {
        SavedRequestAwareAuthenticationSuccessHandler redirection = new SavedRequestAwareAuthenticationSuccessHandler();
        redirection.setRequestCache(requestCache);
        redirection.setDefaultTargetUrl("/");
        return (requete, reponse, authentification) -> {
            limiteur.succes(requete.getParameter(PARAMETRE_EMAIL), requete.getRemoteAddr());
            String retour = retour(requete);
            if (!navigateur.matches(requete)) {
                reponse.setStatus(HttpStatus.NO_CONTENT.value());
            } else if (retour != null) {
                rediriger(requete, reponse, retour);
            } else {
                redirection.onAuthenticationSuccess(requete, reponse, authentification);
            }
        };
    }

    /** Connexion refusée : l'échec est compté, puis retour au formulaire (HTML) ou 401 (API). */
    public AuthenticationFailureHandler echecConnexion() {
        return (requete, reponse, exception) -> {
            limiteur.echec(requete.getParameter(PARAMETRE_EMAIL), requete.getRemoteAddr());
            if (navigateur.matches(requete)) {
                rediriger(requete, reponse, PAGE_CONNEXION + "?erreur" + parametreRetour(requete));
            } else {
                ecrireProbleme(reponse, HttpStatus.UNAUTHORIZED, "Identifiants invalides ou compte suspendu.");
            }
        };
    }

    /** Trop d'échecs récents : la tentative n'est même pas vérifiée (429, avec Retry-After). */
    void connexionBloquee(HttpServletRequest requete, HttpServletResponse reponse, Duration attente) throws IOException {
        bloquer(requete, reponse, attente, PAGE_CONNEXION + "?bloque" + parametreRetour(requete),
                "Trop de tentatives de connexion. Réessayez dans quelques minutes.");
    }

    /** Trop d'inscriptions récentes depuis cette adresse : retour au formulaire (HTML) ou 429 avec Retry-After (API). */
    void inscriptionBloquee(HttpServletRequest requete, HttpServletResponse reponse, Duration attente) throws IOException {
        bloquer(requete, reponse, attente, PAGE_INSCRIPTION + "?bloque",
                "Trop d'inscriptions depuis cette adresse. Réessayez dans quelques minutes.");
    }

    private void bloquer(HttpServletRequest requete, HttpServletResponse reponse, Duration attente,
                         String pageHtml, String detail) throws IOException {
        if (navigateur.matches(requete)) {
            rediriger(requete, reponse, pageHtml);
        } else {
            reponse.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(Math.max(1, attente.toSeconds())));
            ecrireProbleme(reponse, HttpStatus.TOO_MANY_REQUESTS, detail);
        }
    }

    /** Déconnexion : retour à l'accueil (HTML) ou 204 (API). */
    public LogoutSuccessHandler succesDeconnexion() {
        return (requete, reponse, authentification) -> {
            if (navigateur.matches(requete)) {
                rediriger(requete, reponse, "/");
            } else {
                reponse.setStatus(HttpStatus.NO_CONTENT.value());
            }
        };
    }

    private static String retour(HttpServletRequest requete) {
        String retour = requete.getParameter("retour");
        return retour != null && RETOUR_AUTORISE.matcher(retour).matches() ? retour : null;
    }

    private static String parametreRetour(HttpServletRequest requete) {
        String retour = retour(requete);
        return retour == null ? "" : "&retour=" + retour;
    }

    private static void rediriger(HttpServletRequest requete, HttpServletResponse reponse, String chemin) {
        reponse.setStatus(HttpStatus.SEE_OTHER.value());
        reponse.setHeader(HttpHeaders.LOCATION, requete.getContextPath() + chemin);
    }

    private void ecrireProbleme(HttpServletResponse reponse, HttpStatus statut, String detail) throws IOException {
        Map<String, Object> probleme = new LinkedHashMap<>();
        probleme.put("type", "about:blank");
        probleme.put("title", statut.getReasonPhrase());
        probleme.put("status", statut.value());
        probleme.put("detail", detail);
        reponse.setStatus(statut.value());
        reponse.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        reponse.setCharacterEncoding("UTF-8");
        reponse.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        json.writeValue(reponse.getWriter(), probleme);
    }
}
