package fr.donetvous.recherche.web;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import fr.donetvous.annonce.domaine.Categorie;
import fr.donetvous.annonce.domaine.CriteresRecherche;
import fr.donetvous.annonce.domaine.Etat;
import fr.donetvous.annonce.domaine.ModeRemise;
import fr.donetvous.commun.erreur.ErreurApplicative;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.commun.web.PageHtml;
import fr.donetvous.recherche.application.NotificationService;
import fr.donetvous.recherche.application.RechercheSauvegardeeService;

@Controller
@PageHtml
public class RecherchePageController {

    private static final String HTML = MediaType.TEXT_HTML_VALUE;

    private final RechercheSauvegardeeService recherches;
    private final NotificationService notifications;

    public RecherchePageController(RechercheSauvegardeeService recherches, NotificationService notifications) {
        this.recherches = recherches;
        this.notifications = notifications;
    }

    @GetMapping(value = "/moi/recherches", produces = HTML)
    public String lister(Acteur acteur, Model model) {
        model.addAttribute("recherches", recherches.lister(acteur).stream().map(RechercheVues::vue).toList());
        return "recherches/liste";
    }

    /** Sauvegarde les critères de la page de résultats en cours. */
    @PostMapping(value = "/moi/recherches", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE, produces = HTML)
    public String sauvegarder(@RequestParam String nom, @RequestParam(required = false) String q,
                              @RequestParam(required = false) String departement,
                              @RequestParam(required = false) Categorie categorie, @RequestParam(required = false) Etat etat,
                              @RequestParam(required = false) ModeRemise modeRemise,
                              @RequestParam(required = false) List<String> motCle,
                              @RequestParam(defaultValue = "false") boolean alertes,
                              Acteur acteur, RedirectAttributes flash) {
        try {
            String nomRetenu = nom.isBlank() ? "Ma recherche" : nom;
            recherches.creer(acteur, nomRetenu, CriteresRecherche.de(q, departement, categorie, etat, modeRemise, motCle), alertes);
            flash.addFlashAttribute("succes", "Recherche sauvegardée.");
        } catch (ErreurApplicative erreur) {
            flash.addFlashAttribute("erreur", erreur.getMessage());
        }
        return "redirect:/moi/recherches";
    }

    /** Active ou désactive les notifications d'une recherche (PATCH via _method). */
    @PatchMapping(value = "/moi/recherches/{id}", produces = HTML)
    public String changerAlertes(@PathVariable Long id, @RequestParam boolean alertes, Acteur acteur, RedirectAttributes flash) {
        recherches.changerNotifications(acteur, id, alertes);
        flash.addFlashAttribute("succes", alertes ? "Notifications activées." : "Notifications désactivées.");
        return "redirect:/moi/recherches";
    }

    /** Supprime une recherche (DELETE via _method). */
    @DeleteMapping(value = "/moi/recherches/{id}", produces = HTML)
    public String supprimer(@PathVariable Long id, Acteur acteur, RedirectAttributes flash) {
        recherches.supprimer(acteur, id);
        flash.addFlashAttribute("succes", "Recherche supprimée.");
        return "redirect:/moi/recherches";
    }

    @GetMapping(value = "/moi/notifications", produces = HTML)
    public String notifications(@PageableDefault Pageable pageable, Acteur acteur, Model model) {
        model.addAttribute("page", notifications.lister(acteur, false, pageable).map(RechercheVues::vue));
        return "recherches/notifications";
    }

    @PatchMapping(value = "/moi/notifications/{id}", produces = HTML)
    public String marquerLue(@PathVariable Long id, Acteur acteur) {
        notifications.marquerLue(acteur, id);
        return "redirect:/moi/notifications";
    }

    @PatchMapping(value = "/moi/notifications", produces = HTML)
    public String toutMarquerLu(Acteur acteur, RedirectAttributes flash) {
        notifications.toutMarquerLu(acteur);
        flash.addFlashAttribute("succes", "Toutes les notifications sont marquées comme lues.");
        return "redirect:/moi/notifications";
    }
}
