package fr.donetvous.compte.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Crée le premier administrateur à partir de la configuration (variables d'environnement
 * en production). Aucun mot de passe n'est écrit dans les migrations ni dans le code.
 */
@Component
@Order(1)
public class InitialisationAdministrateur implements ApplicationRunner {

    private final CompteService comptes;
    private final String email;
    private final String motDePasse;

    public InitialisationAdministrateur(CompteService comptes,
                                        @Value("${app.admin.email:}") String email,
                                        @Value("${app.admin.mot-de-passe:}") String motDePasse) {
        this.comptes = comptes;
        this.email = email;
        this.motDePasse = motDePasse;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!email.isBlank() && !motDePasse.isBlank()) {
            comptes.creerAdministrateurSiAbsent(email, motDePasse);
        }
    }
}
