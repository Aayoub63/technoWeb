package fr.donetvous.administration.web;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import fr.donetvous.administration.application.ModerationService;
import fr.donetvous.administration.application.ModerationService.FicheUtilisateur;
import fr.donetvous.annonce.domaine.Visibilite;
import fr.donetvous.annonce.web.AnnonceAssembleur;
import fr.donetvous.commun.erreur.ErreurApplicative;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.commun.web.PageHtml;
import fr.donetvous.compte.domaine.StatutCompte;

@Controller
@PageHtml
@RequestMapping(value = "/admin", produces = MediaType.TEXT_HTML_VALUE)
public class AdministrationPageController {

    private final ModerationService moderation;
    private final AnnonceAssembleur annonces;

    public AdministrationPageController(ModerationService moderation, AnnonceAssembleur annonces) {
        this.moderation = moderation;
        this.annonces = annonces;
    }

    /** L'administration s'ouvre sur la modération des annonces. */
    @GetMapping
    public String accueil() {
        return "redirect:/admin/annonces";
    }

    /** Page de la liste des comptes, avec un filtre par statut. */
    @GetMapping("/utilisateurs")
    public String utilisateurs(@RequestParam(required = false) StatutCompte statut, @PageableDefault Pageable pageable, Model model) {
        model.addAttribute("page", moderation.utilisateurs(statut, pageable).map(AdministrationVues::vue));
        model.addAttribute("statut", statut);
        return "admin/utilisateurs";
    }

    /** Page d'un compte : informations, suspension ou réactivation, historique. */
    @GetMapping("/utilisateurs/{id}")
    public String utilisateur(@PathVariable Long id, @PageableDefault Pageable pageable, Model model) {
        FicheUtilisateur fiche = moderation.fiche(id, pageable);
        model.addAttribute("utilisateur", AdministrationVues.vue(fiche.utilisateur()));
        model.addAttribute("nombreAnnonces", fiche.nombreAnnonces());
        model.addAttribute("historique", fiche.historique().map(AdministrationVues::vue).getContent());
        return "admin/utilisateur";
    }

    /** Suspend ou réactive un compte depuis le formulaire (PATCH via _method), puis revient à sa page. */
    @PatchMapping("/utilisateurs/{id}")
    public String changerStatut(@PathVariable Long id, @RequestParam StatutCompte statut, @RequestParam String motif,
                                Acteur admin, RedirectAttributes flash) {
        try {
            if (statut == StatutCompte.SUSPENDU) {
                moderation.suspendre(admin, id, motif);
                flash.addFlashAttribute("succes", "Compte suspendu ; ses sessions ont été fermées.");
            } else {
                moderation.reactiver(admin, id, motif);
                flash.addFlashAttribute("succes", "Compte réactivé.");
            }
        } catch (ErreurApplicative erreur) {
            flash.addFlashAttribute("erreur", erreur.getMessage());
        }
        return "redirect:/admin/utilisateurs/" + id;
    }

    /** Page de modération des annonces, avec un filtre par visibilité. */
    @GetMapping("/annonces")
    public String annonces(@RequestParam(required = false) Visibilite visibilite, @PageableDefault Pageable pageable,
                           Acteur admin, Model model) {
        model.addAttribute("page", moderation.annonces(visibilite, pageable).map(a -> annonces.vue(a, admin)));
        model.addAttribute("visibilite", visibilite);
        return "admin/annonces";
    }

    /** Masque ou rétablit une annonce depuis le formulaire (PATCH via _method). */
    @PatchMapping("/annonces/{id}")
    public String changerVisibilite(@PathVariable Long id, @RequestParam Visibilite visibilite, @RequestParam String motif,
                                    Acteur admin, RedirectAttributes flash) {
        try {
            if (visibilite == Visibilite.MASQUEE) {
                moderation.masquerAnnonce(admin, id, motif);
                flash.addFlashAttribute("succes", "Annonce masquée.");
            } else {
                moderation.reafficherAnnonce(admin, id, motif);
                flash.addFlashAttribute("succes", "Annonce de nouveau visible.");
            }
        } catch (ErreurApplicative erreur) {
            flash.addFlashAttribute("erreur", erreur.getMessage());
        }
        return "redirect:/admin/annonces";
    }

    @GetMapping("/journal")
    public String journal(@PageableDefault(size = 50) Pageable pageable, Model model) {
        model.addAttribute("page", moderation.journal(pageable).map(AdministrationVues::vue));
        return "admin/journal";
    }
}
