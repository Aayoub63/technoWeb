package fr.donetvous.lot.web;

import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

import fr.donetvous.annonce.application.ConsultationAnnonces;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.commun.erreur.ErreurApplicative;
import fr.donetvous.commun.http.PolitiqueCache;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.commun.web.PageHtml;
import fr.donetvous.lot.application.ConsultationLots;
import fr.donetvous.lot.application.LotPermissions;
import fr.donetvous.lot.application.LotService;
import fr.donetvous.lot.domaine.Lot;

@Controller
@PageHtml
public class LotPageController {

    private static final String HTML = MediaType.TEXT_HTML_VALUE;
    private static final String FORMULAIRE = MediaType.APPLICATION_FORM_URLENCODED_VALUE;

    private final ConsultationLots consultation;
    private final ConsultationAnnonces annonces;
    private final LotService service;
    private final LotAssembleur assembleur;
    private final LotPermissions permissions;

    public LotPageController(ConsultationLots consultation, ConsultationAnnonces annonces, LotService service,
                             LotAssembleur assembleur, LotPermissions permissions) {
        this.consultation = consultation;
        this.annonces = annonces;
        this.service = service;
        this.assembleur = assembleur;
        this.permissions = permissions;
    }

    @GetMapping(value = "/lots", produces = HTML)
    public String liste(@PageableDefault Pageable pageable, Acteur acteur, Model model, HttpServletResponse reponse) {
        Page<Lot> page = consultation.visibles(pageable);
        Map<Long, List<Annonce>> contenus = consultation.annoncesDe(page);
        model.addAttribute("page", page.map(lot -> assembleur.vue(lot, contenus.get(lot.getId()), acteur)));
        PolitiqueCache.pagePublique(reponse, acteur, PolitiqueCache.COLLECTION);
        return "lots/liste";
    }

    @GetMapping(value = "/moi/lots", produces = HTML)
    public String mesLots(@PageableDefault Pageable pageable, Acteur acteur, Model model) {
        Page<Lot> page = consultation.duDonneur(acteur, pageable);
        Map<Long, List<Annonce>> contenus = consultation.annoncesDe(page);
        model.addAttribute("page", page.map(lot -> assembleur.vue(lot, contenus.get(lot.getId()), acteur)));
        return "lots/mes-lots";
    }

    /** Page d'un lot, avec les actions permises et les annonces que le donneur peut encore ajouter. */
    @GetMapping(value = "/lots/{id}", produces = HTML)
    public String detail(@PathVariable Long id, Acteur acteur, Model model, HttpServletResponse reponse) {
        Lot lot = consultation.consulter(acteur, id);
        List<Annonce> contenu = consultation.annoncesDe(lot);
        model.addAttribute("lot", assembleur.vue(lot, contenu, acteur));
        model.addAttribute("version", lot.getVersion());
        model.addAttribute("droits", new DroitsLot(permissions.peutRenommer(acteur, lot), permissions.peutComposer(acteur, lot),
                permissions.peutDonner(acteur, lot), permissions.peutAnnulerReservation(acteur, lot),
                permissions.peutContacter(acteur, lot, contenu)));
        if (permissions.peutComposer(acteur, lot)) {
            model.addAttribute("ajoutables", annonces.groupables(acteur));
        }
        PolitiqueCache.pagePublique(reponse, acteur, PolitiqueCache.RESSOURCE);
        return "lots/detail";
    }

    @GetMapping(value = "/lots/nouveau", produces = HTML)
    public String nouveau(Acteur acteur, Model model) {
        model.addAttribute("formulaire", new LotFormulaire());
        model.addAttribute("groupables", annonces.groupables(acteur));
        return "lots/formulaire";
    }

    /** Crée le lot, puis redirige vers lui (303) ou réaffiche le formulaire. */
    @PostMapping(value = "/lots", consumes = FORMULAIRE, produces = HTML)
    public String creer(@Valid @ModelAttribute("formulaire") LotFormulaire formulaire, BindingResult erreurs,
                        Acteur acteur, Model model, RedirectAttributes flash) {
        if (!erreurs.hasErrors()) {
            try {
                Lot lot = service.creer(acteur, formulaire.getTitre(), formulaire.getAnnonces() == null ? List.of() : formulaire.getAnnonces());
                flash.addFlashAttribute("succes", "Lot créé.");
                return "redirect:/lots/" + lot.getId();
            } catch (ErreurApplicative erreur) {
                model.addAttribute("erreurGlobale", erreur.getMessage());
            }
        }
        model.addAttribute("groupables", annonces.groupables(acteur));
        return "lots/formulaire";
    }

    /** Renomme le lot (PUT via _method). */
    @PutMapping(value = "/lots/{id}", consumes = FORMULAIRE, produces = HTML)
    public String renommer(@PathVariable Long id, @RequestParam String titre, @RequestParam Long version,
                           Acteur acteur, RedirectAttributes flash) {
        service.renommer(acteur, id, titre, version);
        flash.addFlashAttribute("succes", "Lot renommé.");
        return "redirect:/lots/" + id;
    }

    /** Marque le lot comme donné (PATCH via _method). */
    @PatchMapping(value = "/lots/{id}", produces = HTML)
    public String donner(@PathVariable Long id, @RequestParam Long version, Acteur acteur, RedirectAttributes flash) {
        service.marquerDonne(acteur, id, version);
        flash.addFlashAttribute("succes", "Lot marqué comme donné, avec toutes ses annonces.");
        return "redirect:/lots/" + id;
    }

    /** Dissout le lot (DELETE via _method), puis revient à « Mes lots ». */
    @DeleteMapping(value = "/lots/{id}", produces = HTML)
    public String dissoudre(@PathVariable Long id, @RequestParam Long version, Acteur acteur, RedirectAttributes flash) {
        service.dissoudre(acteur, id, version);
        flash.addFlashAttribute("succes", "Lot dissous : ses annonces sont de nouveau proposées individuellement.");
        return "redirect:/moi/lots";
    }

    /** Ajoute une annonce au lot (PUT via _method). */
    @PutMapping(value = "/lots/{id}/annonces/{annonceId}", produces = HTML)
    public String ajouter(@PathVariable Long id, @PathVariable Long annonceId, Acteur acteur, RedirectAttributes flash) {
        service.ajouterAnnonce(acteur, id, annonceId);
        flash.addFlashAttribute("succes", "Annonce ajoutée au lot.");
        return "redirect:/lots/" + id;
    }

    /** Sort une annonce du lot (DELETE via _method). */
    @DeleteMapping(value = "/lots/{id}/annonces/{annonceId}", produces = HTML)
    public String retirer(@PathVariable Long id, @PathVariable Long annonceId, Acteur acteur, RedirectAttributes flash) {
        service.retirerAnnonce(acteur, id, annonceId);
        flash.addFlashAttribute("succes", "Annonce retirée du lot.");
        return "redirect:/lots/" + id;
    }

    public record DroitsLot(boolean renommer, boolean composer, boolean donner, boolean annulerReservation, boolean contacter) {
    }
}
