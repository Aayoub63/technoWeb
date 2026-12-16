package fr.donetvous.favori.web;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import fr.donetvous.annonce.web.AnnonceAssembleur;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.commun.web.PageHtml;
import fr.donetvous.favori.application.FavoriService;

/** Pages HTML des favoris du membre connecté. */
@Controller
@PageHtml
public class FavoriPageController {

    private final FavoriService service;
    private final AnnonceAssembleur annonces;

    public FavoriPageController(FavoriService service, AnnonceAssembleur annonces) {
        this.service = service;
        this.annonces = annonces;
    }

    @GetMapping(value = "/moi/favoris", produces = MediaType.TEXT_HTML_VALUE)
    public String lister(@PageableDefault Pageable pageable, Acteur acteur, Model model) {
        model.addAttribute("page", service.lister(acteur, pageable).map(f -> annonces.vueCitee(f.getAnnonce(), acteur)));
        return "favoris/liste";
    }

    /** Ajoute l'annonce aux favoris (PUT via _method), puis revient à l'annonce. */
    @PutMapping(value = "/moi/favoris/{annonceId}", produces = MediaType.TEXT_HTML_VALUE)
    public String ajouter(@PathVariable Long annonceId, Acteur acteur, RedirectAttributes flash) {
        service.ajouter(acteur, annonceId);
        flash.addFlashAttribute("succes", "Annonce ajoutée à vos favoris.");
        return "redirect:/annonces/" + annonceId;
    }

    /** Retire l'annonce des favoris, puis revient à la page d'origine (liste blanche). */
    @DeleteMapping(value = "/moi/favoris/{annonceId}", produces = MediaType.TEXT_HTML_VALUE)
    public String retirer(@PathVariable Long annonceId, @RequestParam(defaultValue = "/moi/favoris") String retour,
                          Acteur acteur, RedirectAttributes flash) {
        service.retirer(acteur, annonceId);
        flash.addFlashAttribute("succes", "Annonce retirée de vos favoris.");
        // Seules deux destinations locales sont acceptées : pas de redirection ouverte.
        return "redirect:" + (retour.matches("/(moi/favoris|annonces/\\d+)") ? retour : "/moi/favoris");
    }
}
