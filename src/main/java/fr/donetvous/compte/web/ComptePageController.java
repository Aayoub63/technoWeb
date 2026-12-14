package fr.donetvous.compte.web;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import fr.donetvous.commun.erreur.ErreurApplicative;
import fr.donetvous.commun.http.PolitiqueCache;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.commun.web.PageHtml;
import fr.donetvous.compte.application.CompteService;
import fr.donetvous.compte.domaine.Genre;
import fr.donetvous.compte.domaine.Utilisateur;

/** Pages HTML du compte : connexion, inscription, espace personnel et profil public. */
@Controller
@PageHtml
public class ComptePageController {

    private static final String HTML = MediaType.TEXT_HTML_VALUE;

    private final CompteService comptes;

    public ComptePageController(CompteService comptes) {
        this.comptes = comptes;
    }

    /** Formulaire de connexion ; un utilisateur déjà connecté va sur son espace. */
    @GetMapping(value = "/connexion", produces = HTML)
    public String connexion(Acteur acteur) {
        return acteur.estAnonyme() ? "compte/connexion" : "redirect:/moi";
    }

    @GetMapping(value = "/inscription", produces = HTML)
    public String formulaireInscription(Model model) {
        model.addAttribute("inscription", new InscriptionFormulaire());
        model.addAttribute("genres", Genre.values());
        return "compte/inscription";
    }

    /** Crée le compte, puis renvoie vers la connexion ; réaffiche le formulaire en cas d'erreur. */
    @PostMapping(value = "/inscription", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE, produces = HTML)
    public String inscrire(@Valid @ModelAttribute("inscription") InscriptionFormulaire inscription, BindingResult erreurs,
                           Model model, RedirectAttributes flash) {
        model.addAttribute("genres", Genre.values());
        if (erreurs.hasErrors()) {
            return "compte/inscription";
        }
        try {
            comptes.inscrire(inscription.commande());
        } catch (ErreurApplicative erreur) {
            model.addAttribute("erreurGlobale", erreur.getMessage());
            return "compte/inscription";
        }
        flash.addFlashAttribute("succes", "Compte créé : vous pouvez vous connecter.");
        return "redirect:/connexion";
    }

    /** Espace personnel : liens vers les annonces, lots, favoris, recherches et messages. */
    @GetMapping(value = "/moi", produces = HTML)
    public String moi(Acteur acteur, Model model) {
        model.addAttribute("compte", CompteVue.de(comptes.exiger(acteur.id())));
        model.addAttribute("genres", Genre.values());
        return "compte/moi";
    }

    /** Change le genre déclaré (PATCH via _method) ; une valeur vide signifie « non précisé ». */
    @PatchMapping(value = "/moi", produces = HTML)
    public String changerGenre(@RequestParam(required = false) Genre genre, Acteur acteur, RedirectAttributes flash) {
        comptes.changerGenre(acteur.id(), genre);
        flash.addFlashAttribute("succes", "Profil mis à jour.");
        return "redirect:/moi";
    }

    @GetMapping(value = "/utilisateurs/{id}", produces = HTML)
    public String profil(@PathVariable Long id, Acteur acteur, Model model, HttpServletResponse reponse) {
        Utilisateur utilisateur = comptes.profilPublic(id);
        model.addAttribute("profil", new ProfilVue(utilisateur.getId(), utilisateur.getNomAffiche(), utilisateur.getDateInscription()));
        PolitiqueCache.pagePublique(reponse, acteur, PolitiqueCache.RESSOURCE);
        return "compte/profil";
    }
}
