package fr.donetvous.commun.securite;

import java.io.IOException;
import java.time.Duration;
import java.util.Optional;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpMethod;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Refuse une tentative de connexion avant toute vérification du mot de passe quand les échecs récents
 * ont atteint la limite. Volontairement pas un bean : il ne doit exister que dans la chaîne de sécurité.
 */
class FiltreLimiteConnexions extends OncePerRequestFilter {

    private final LimiteurConnexions limiteur;
    private final ReponsesSecurite reponses;

    FiltreLimiteConnexions(LimiteurConnexions limiteur, ReponsesSecurite reponses) {
        this.limiteur = limiteur;
        this.reponses = reponses;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest requete) {
        String chemin = requete.getRequestURI().substring(requete.getContextPath().length());
        return !HttpMethod.POST.matches(requete.getMethod()) || !ReponsesSecurite.PAGE_CONNEXION.equals(chemin);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requete, HttpServletResponse reponse, FilterChain chaine)
            throws ServletException, IOException {
        Optional<Duration> attente = limiteur.attente(requete.getParameter(ReponsesSecurite.PARAMETRE_EMAIL), requete.getRemoteAddr());
        if (attente.isPresent()) {
            reponses.connexionBloquee(requete, reponse, attente.get());
            return;
        }
        chaine.doFilter(requete, reponse);
    }
}
