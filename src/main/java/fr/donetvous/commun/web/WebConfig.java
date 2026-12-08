package fr.donetvous.commun.web;

import java.io.IOException;
import java.time.Clock;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.filter.ShallowEtagHeaderFilter;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.ContentNegotiationConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;

import fr.donetvous.commun.securite.ActeurArgumentResolver;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    /** Juste avant la chaîne de Spring Security (ordre -100), après le filtre de session. */
    private static final int ORDRE_FILTRE_ETAG = -110;

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new ActeurArgumentResolver());
    }

    /**
     * Sans préférence explicite (Accept absent ou "*\/*"), la représentation servie est HAL.
     * Un navigateur demande text/html explicitement et reçoit donc la page.
     */
    @Override
    public void configureContentNegotiation(ContentNegotiationConfigurer configurer) {
        configurer.defaultContentType(MediaTypes.HAL_JSON, MediaType.APPLICATION_JSON);
    }

    /**
     * ETag calculé sur le corps des réponses GET. Le filtre ignore de lui-même les réponses
     * en no-store (données privées, pages authentifiées) et ne remplace pas un ETag déjà posé.
     */
    @Bean
    FilterRegistrationBean<ShallowEtagHeaderFilter> filtreEtag() {
        FilterRegistrationBean<ShallowEtagHeaderFilter> enregistrement = new FilterRegistrationBean<>(new ShallowEtagHeaderFilter());
        enregistrement.setOrder(ORDRE_FILTRE_ETAG);
        return enregistrement;
    }

    /** Les représentations dépendent de Accept et de la session : les caches doivent les distinguer. */
    @Bean
    FilterRegistrationBean<OncePerRequestFilter> filtreVary() {
        OncePerRequestFilter vary = new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest requete, HttpServletResponse reponse, FilterChain chaine)
                    throws ServletException, IOException {
                if (!estStatique(requete)) {
                    reponse.setHeader(HttpHeaders.VARY, "Accept, Cookie");
                }
                chaine.doFilter(requete, reponse);
            }
        };
        FilterRegistrationBean<OncePerRequestFilter> enregistrement = new FilterRegistrationBean<>(vary);
        enregistrement.setOrder(ORDRE_FILTRE_ETAG - 1);
        return enregistrement;
    }

    /** Les fichiers statiques ne dépendent ni de Accept ni du cookie : pas de Vary, cache maximal. */
    private static boolean estStatique(HttpServletRequest requete) {
        String chemin = requete.getRequestURI().substring(requete.getContextPath().length());
        return chemin.startsWith("/css/") || chemin.startsWith("/js/") || chemin.startsWith("/img/") || chemin.startsWith("/fonts/");
    }

    /** Toutes les redirections "redirect:" deviennent des 303 See Other (motif Post/Redirect/Get). */
    @Bean
    static BeanPostProcessor redirections303() {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                if (bean instanceof ThymeleafViewResolver resolveur) {
                    resolveur.setRedirectHttp10Compatible(false);
                }
                return bean;
            }
        };
    }

    @Bean
    Clock horloge() {
        return Clock.systemUTC();
    }
}
