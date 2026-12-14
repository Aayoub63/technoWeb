package fr.donetvous.annonce.web;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import fr.donetvous.annonce.application.AnnoncePermissions;
import fr.donetvous.annonce.application.AnnonceService;
import fr.donetvous.annonce.application.ConsultationAnnonces;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.Categorie;
import fr.donetvous.annonce.domaine.Etat;
import fr.donetvous.annonce.domaine.ModeRemise;
import fr.donetvous.commun.erreur.ErreurApplicative;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.commun.http.PolitiqueCache;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.commun.web.PageHtml;

/**
 * Pages HTML des annonces. Les formulaires envoient PUT, PATCH et DELETE via le champ
 * caché _method ; chaque POST réussi répond par une redirection 303.
 */
@Controller
@PageHtml
public class AnnoncePageController {

    private static final String HTML = MediaType.TEXT_HTML_VALUE;
    private static final String FORMULAIRE = MediaType.APPLICATION_FORM_URLENCODED_VALUE;

    private final ConsultationAnnonces consultation;
    private final AnnonceService service;
    private final AnnonceAssembleur assembleur;
    private final AnnoncePermissions permissions;

    public AnnoncePageController(ConsultationAnnonces consultation, AnnonceService service,
                                 AnnonceAssembleur assembleur, AnnoncePermissions permissions) {
        this.consultation = consultation;
        this.service = service;
        this.assembleur = assembleur;
        this.permissions = permissions;
    }

    /** Page de recherche des annonces, avec les filtres et la pagination. */
    @GetMapping(value = "/annonces", produces = HTML)
    public String liste(@ModelAttribute("filtres") FiltresAnnonces filtres,
                        @PageableDefault(sort = "datePublication", direction = Sort.Direction.DESC) Pageable pageable,
                        Acteur acteur, Model model, HttpServletResponse reponse) {
        Page<Annonce> page = consultation.rechercher(filtres.criteres(), pageable);
        model.addAttribute("page", page.map(annonce -> assembleur.vue(annonce, acteur)));
        ajouterReferentiels(model);
        PolitiqueCache.pagePublique(reponse, acteur, PolitiqueCache.COLLECTION);
        return "annonces/liste";
    }

    /** Page d'une annonce, avec les boutons permis à l'acteur. */
    @GetMapping(value = "/annonces/{id}", produces = HTML)
    public String detail(@PathVariable Long id, Acteur acteur, Model model, HttpServletResponse reponse) {
        Annonce annonce = consultation.consulter(acteur, id);
        model.addAttribute("annonce", assembleur.vue(annonce, acteur));
        model.addAttribute("version", annonce.getVersion());
        model.addAttribute("droits", new DroitsAnnonce(
                permissions.peutModifier(acteur, annonce), permissions.peutMarquerDonnee(acteur, annonce),
                permissions.peutRetirer(acteur, annonce), permissions.peutAnnulerReservation(acteur, annonce),
                permissions.peutContacter(acteur, annonce), permissions.peutMettreEnFavori(acteur, annonce),
                permissions.peutModerer(acteur), annonce.estAuteur(acteur.id())));
        PolitiqueCache.pagePublique(reponse, acteur, PolitiqueCache.RESSOURCE);
        return "annonces/detail";
    }

    @GetMapping(value = "/annonces/nouvelle", produces = HTML)
    public String nouvelle(Model model) {
        model.addAttribute("formulaire", new AnnonceFormulaire());
        ajouterReferentiels(model);
        return "annonces/formulaire";
    }

    /** Publie l'annonce du formulaire, puis redirige vers elle (303) ou réaffiche les erreurs. */
    @PostMapping(value = "/annonces", consumes = FORMULAIRE, produces = HTML)
    public String publier(@Valid @ModelAttribute("formulaire") AnnonceFormulaire formulaire, BindingResult erreurs,
                          Acteur acteur, Model model, RedirectAttributes flash) {
        if (erreurs.hasErrors()) {
            ajouterReferentiels(model);
            return "annonces/formulaire";
        }
        try {
            Annonce annonce = service.publier(acteur, formulaire.contenu());
            flash.addFlashAttribute("succes", "Votre annonce est publiée.");
            return "redirect:/annonces/" + annonce.getId();
        } catch (ErreurApplicative erreur) {
            return reafficher(erreur, model);
        }
    }

    /** Formulaire de modification, réservé à l'auteur. */
    @GetMapping(value = "/annonces/{id}/modifier", produces = HTML)
    public String edition(@PathVariable Long id, Acteur acteur, Model model) {
        Annonce annonce = service.pourModification(acteur, id);
        model.addAttribute("formulaire", AnnonceFormulaire.depuis(annonce));
        model.addAttribute("annonceId", id);
        ajouterReferentiels(model);
        return "annonces/formulaire";
    }

    /** Enregistre la modification (PUT via _method) ; une version périmée donne 409. */
    @PutMapping(value = "/annonces/{id}", consumes = FORMULAIRE, produces = HTML)
    public String modifier(@PathVariable Long id, @Valid @ModelAttribute("formulaire") AnnonceFormulaire formulaire,
                           BindingResult erreurs, Acteur acteur, Model model, RedirectAttributes flash) {
        if (formulaire.getVersion() == null) {
            throw new Erreurs.RequeteIncorrecte("Version de l'annonce manquante : rechargez le formulaire.");
        }
        if (erreurs.hasErrors()) {
            model.addAttribute("annonceId", id);
            ajouterReferentiels(model);
            return "annonces/formulaire";
        }
        try {
            service.modifier(acteur, id, formulaire.contenu(), formulaire.getVersion());
        } catch (ErreurApplicative erreur) {
            model.addAttribute("annonceId", id);
            return reafficher(erreur, model);
        }
        flash.addFlashAttribute("succes", "Annonce modifiée.");
        return "redirect:/annonces/" + id;
    }

    /** Marque l'annonce comme donnée (PATCH via _method). */
    @PatchMapping(value = "/annonces/{id}", produces = HTML)
    public String marquerDonnee(@PathVariable Long id, @RequestParam Long version, Acteur acteur, RedirectAttributes flash) {
        service.marquerDonnee(acteur, id, version);
        flash.addFlashAttribute("succes", "Annonce marquée comme donnée. Merci pour ce don !");
        return "redirect:/annonces/" + id;
    }

    /** Retire l'annonce (DELETE via _method), puis revient à « Mes annonces ». */
    @DeleteMapping(value = "/annonces/{id}", produces = HTML)
    public String retirer(@PathVariable Long id, @RequestParam Long version, Acteur acteur, RedirectAttributes flash) {
        service.retirer(acteur, id, version);
        flash.addFlashAttribute("succes", "Annonce retirée.");
        return "redirect:/moi/annonces";
    }

    /** Page « Mes annonces » : toutes les annonces du membre. */
    @GetMapping(value = "/moi/annonces", produces = HTML)
    public String mesAnnonces(@PageableDefault Pageable pageable, Acteur acteur, Model model) {
        model.addAttribute("page", consultation.deLAuteur(acteur, pageable).map(annonce -> assembleur.vue(annonce, acteur)));
        return "annonces/mes-annonces";
    }

    private String reafficher(ErreurApplicative erreur, Model model) {
        model.addAttribute("erreurGlobale", erreur.getMessage());
        ajouterReferentiels(model);
        return "annonces/formulaire";
    }

    private void ajouterReferentiels(Model model) {
        model.addAttribute("departements", consultation.departements());
        model.addAttribute("categories", Categorie.values());
        model.addAttribute("etats", Etat.values());
        model.addAttribute("modesRemise", ModeRemise.values());
    }

    public record DroitsAnnonce(boolean modifier, boolean donner, boolean retirer, boolean annulerReservation,
                                boolean contacter, boolean favori, boolean moderer, boolean auteur) {
    }
}
