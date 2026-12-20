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
 * Compte chaque inscription (formulaire ou API) et refuse celles qui dépassent la limite de l'adresse IP,
 * avant toute validation. Volontairement pas un bean : il ne doit exister que dans la chaîne de sécurité.
 */
class FiltreLimiteInscriptions extends OncePerRequestFilter {

    private final LimiteurInscriptions limiteur;
    private final ReponsesSecurite reponses;

    FiltreLimiteInscriptions(LimiteurInscriptions limiteur, ReponsesSecurite reponses) {
        this.limiteur = limiteur;
        this.reponses = reponses;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest requete) {
        String chemin = requete.getRequestURI().substring(requete.getContextPath().length());
        return !HttpMethod.POST.matches(requete.getMethod()) || !ReponsesSecurite.PAGE_INSCRIPTION.equals(chemin);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requete, HttpServletResponse reponse, FilterChain chaine)
            throws ServletException, IOException {
        Optional<Duration> attente = limiteur.attente(requete.getRemoteAddr());
        if (attente.isPresent()) {
            reponses.inscriptionBloquee(requete, reponse, attente.get());
            return;
        }
        limiteur.tentative(requete.getRemoteAddr());
        chaine.doFilter(requete, reponse);
    }
}
