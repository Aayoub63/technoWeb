package fr.donetvous.compte.web;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.commun.web.PageHtml;
import fr.donetvous.compte.application.CompteService;

/**
 * Compte affiché dans le bandeau (nom et avatar), relu à chaque page : un changement de profil
 * apparaît aussitôt, sans dépendre de la copie gardée dans la session.
 */
@ControllerAdvice(annotations = PageHtml.class)
public class BandeauCompte {

    private final CompteService comptes;

    public BandeauCompte(CompteService comptes) {
        this.comptes = comptes;
    }

    @ModelAttribute("compteCourant")
    public CompteVue compteCourant(Acteur acteur, HttpServletRequest requete) {
        boolean pageAffichee = "GET".equals(requete.getMethod());
        return pageAffichee && !acteur.estAnonyme() ? CompteVue.de(comptes.exiger(acteur.id())) : null;
    }
}
