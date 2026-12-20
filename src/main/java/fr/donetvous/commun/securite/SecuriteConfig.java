package fr.donetvous.commun.securite;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;

import tools.jackson.databind.json.JsonMapper;

/**
 * Une seule chaîne de filtres et un seul mécanisme d'authentification (la session),
 * pour tous les clients : le CSRF s'applique donc partout, sans exception.
 * Les droits sont vérifiés à trois niveaux : URL (ici), rôle (@PreAuthorize sur les
 * services d'administration) et propriété (dans chaque service métier).
 */
@Configuration
@EnableMethodSecurity
public class SecuriteConfig {

    private static final String MEMBRE = Role.MEMBRE.name();
    private static final String ADMIN = Role.ADMIN.name();
    /** Lisibles sans compte, en GET comme en HEAD. */
    private static final String[] PAGES_PUBLIQUES = {"/", "/annonces", "/annonces/*", "/lots", "/lots/*",
            "/utilisateurs/*", "/csrf", ReponsesSecurite.PAGE_CONNEXION, ReponsesSecurite.PAGE_INSCRIPTION};

    @Bean
    SecurityFilterChain filtres(HttpSecurity http, LimiteurConnexions limiteur, LimiteurInscriptions limiteurInscriptions,
                                JsonMapper json) throws Exception {
        HttpSessionRequestCache requestCache = new HttpSessionRequestCache();
        ReponsesSecurite reponses = new ReponsesSecurite(requestCache, limiteur, json);
        // Seules les pages HTML mémorisent la requête d'origine : un client API reçoit un 401
        // sans qu'une session soit créée pour lui.
        requestCache.setRequestMatcher(reponses.navigateur());

        http
            .authorizeHttpRequests(regles -> regles
                .requestMatchers("/css/**", "/js/**", "/img/**", "/fonts/**", "/favicon.ico", "/error", "/actuator/health/**").permitAll()
                .requestMatchers("/admin/**").hasRole(ADMIN)
                .requestMatchers("/moi").authenticated()
                .requestMatchers("/moi/**", "/conversations/**").hasRole(MEMBRE)
                .requestMatchers(HttpMethod.GET, "/annonces/nouvelle", "/annonces/*/modifier",
                        "/annonces/*/reservation", "/lots/nouveau", "/lots/*/reservation").hasRole(MEMBRE)
                .requestMatchers(HttpMethod.GET, PAGES_PUBLIQUES).permitAll()
                .requestMatchers(HttpMethod.HEAD, PAGES_PUBLIQUES).permitAll()
                .requestMatchers(HttpMethod.POST, ReponsesSecurite.PAGE_INSCRIPTION).anonymous()
                .requestMatchers("/annonces/**", "/lots/**").hasRole(MEMBRE)
                .anyRequest().authenticated())
            .formLogin(formulaire -> formulaire
                .loginPage(ReponsesSecurite.PAGE_CONNEXION)
                .loginProcessingUrl(ReponsesSecurite.PAGE_CONNEXION)
                .usernameParameter("email")
                .passwordParameter("motDePasse")
                .successHandler(reponses.succesConnexion())
                .failureHandler(reponses.echecConnexion())
                .permitAll())
            .logout(deconnexion -> deconnexion
                .logoutUrl("/deconnexion")
                .invalidateHttpSession(true)
                .deleteCookies("SESSION")
                .logoutSuccessHandler(reponses.succesDeconnexion()))
            .addFilterBefore(new FiltreLimiteConnexions(limiteur, reponses), UsernamePasswordAuthenticationFilter.class)
            .addFilterBefore(new FiltreLimiteInscriptions(limiteurInscriptions, reponses), UsernamePasswordAuthenticationFilter.class)
            .requestCache(cache -> cache.requestCache(requestCache))
            .exceptionHandling(erreurs -> erreurs
                .authenticationEntryPoint(reponses.pointEntree())
                .accessDeniedHandler(reponses.accesRefuse()))
            .headers(entetes -> entetes
                .contentSecurityPolicy(csp -> csp.policyDirectives(
                    "default-src 'self'; img-src 'self' data:; style-src 'self'; script-src 'self'; "
                        + "form-action 'self'; frame-ancestors 'none'; base-uri 'self'")));
        return http.build();
    }

    @Bean
    PasswordEncoder encodeurMotDePasse() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
