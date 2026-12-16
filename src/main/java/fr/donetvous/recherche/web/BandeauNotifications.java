package fr.donetvous.recherche.web;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.commun.web.PageHtml;
import fr.donetvous.recherche.application.NotificationService;

/** Compteur de notifications non lues affiché dans le bandeau des pages HTML. */
@ControllerAdvice(annotations = PageHtml.class)
public class BandeauNotifications {

    private final NotificationService notifications;

    public BandeauNotifications(NotificationService notifications) {
        this.notifications = notifications;
    }

    /** Nombre de notifications non lues pour le bandeau ; calculé seulement pour un membre, sur un GET. */
    @ModelAttribute("nbNotifications")
    public Long nbNotifications(Acteur acteur, HttpServletRequest requete) {
        boolean pageAffichee = "GET".equals(requete.getMethod());
        return pageAffichee && acteur.estMembre() ? notifications.nombreNonLues(acteur) : null;
    }
}
