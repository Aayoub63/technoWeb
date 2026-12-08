package fr.donetvous.commun.securite;

import org.springframework.core.MethodParameter;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** Permet aux contrôleurs de recevoir directement un paramètre {@link Acteur}. */
public class ActeurArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return Acteur.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        return acteurCourant();
    }

    /** Acteur de la requête en cours, ou {@link Acteur#ANONYME} s'il n'est pas connecté. */
    public static Acteur acteurCourant() {
        Authentication authentification = SecurityContextHolder.getContext().getAuthentication();
        if (authentification != null && authentification.getPrincipal() instanceof UtilisateurConnecte utilisateur) {
            return utilisateur.acteur();
        }
        return Acteur.ANONYME;
    }
}
