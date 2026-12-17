package fr.donetvous.messagerie.web;

import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import fr.donetvous.annonce.application.AnnoncePermissions;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.commun.erreur.ErreurApplicative;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.commun.web.PageHtml;
import fr.donetvous.lot.application.LotPermissions;
import fr.donetvous.lot.domaine.Lot;
import fr.donetvous.messagerie.application.ConversationService;
import fr.donetvous.messagerie.domaine.Conversation;

@Controller
@PageHtml
public class MessageriePageController {

    private static final String HTML = MediaType.TEXT_HTML_VALUE;
    private static final String FORMULAIRE = MediaType.APPLICATION_FORM_URLENCODED_VALUE;

    private final ConversationService service;
    private final AnnoncePermissions permissionsAnnonce;
    private final LotPermissions permissionsLot;

    public MessageriePageController(ConversationService service, AnnoncePermissions permissionsAnnonce,
                                    LotPermissions permissionsLot) {
        this.service = service;
        this.permissionsAnnonce = permissionsAnnonce;
        this.permissionsLot = permissionsLot;
    }

    @GetMapping(value = "/moi/conversations", produces = HTML)
    public String lister(@PageableDefault Pageable pageable, Acteur acteur, Model model) {
        Page<Conversation> page = service.lister(acteur, pageable);
        Map<Long, Long> nonLus = service.nonLus(acteur, page.getContent());
        model.addAttribute("page", page.map(c -> MessagerieVues.vue(c, acteur, nonLus.get(c.getId()))));
        return "messagerie/liste";
    }

    /** L'affichage ne marque rien comme lu : la page envoie ensuite un PATCH explicite (script). */
    @GetMapping(value = "/conversations/{id}", produces = HTML)
    public String consulter(@PathVariable Long id, Acteur acteur, Model model) {
        Conversation conversation = service.consulter(acteur, id);
        model.addAttribute("conversation", MessagerieVues.vue(conversation, acteur, service.nonLus(acteur, conversation)));
        model.addAttribute("messages", service.derniersMessages(acteur, id).stream()
                .map(m -> MessagerieVues.vue(m, acteur)).toList());
        model.addAttribute("reservation", optionsDeReservation(conversation, acteur));
        return "messagerie/conversation";
    }

    /** Envoie le premier message sur une annonce, puis ouvre la conversation. */
    @PostMapping(value = "/annonces/{id}/conversations", consumes = FORMULAIRE, produces = HTML)
    public String contacterPourAnnonce(@PathVariable Long id, @RequestParam String message, Acteur acteur, RedirectAttributes flash) {
        try {
            return "redirect:/conversations/" + service.contacterPourAnnonce(acteur, id, message).conversation().getId();
        } catch (ErreurApplicative erreur) {
            flash.addFlashAttribute("erreur", erreur.getMessage());
            return "redirect:/annonces/" + id;
        }
    }

    /** Envoie le premier message sur un lot, puis ouvre la conversation. */
    @PostMapping(value = "/lots/{id}/conversations", consumes = FORMULAIRE, produces = HTML)
    public String contacterPourLot(@PathVariable Long id, @RequestParam String message, Acteur acteur, RedirectAttributes flash) {
        try {
            return "redirect:/conversations/" + service.contacterPourLot(acteur, id, message).conversation().getId();
        } catch (ErreurApplicative erreur) {
            flash.addFlashAttribute("erreur", erreur.getMessage());
            return "redirect:/lots/" + id;
        }
    }

    /** Répond dans la conversation, puis la réaffiche. */
    @PostMapping(value = "/conversations/{id}/messages", consumes = FORMULAIRE, produces = HTML)
    public String envoyer(@PathVariable Long id, @RequestParam String message, Acteur acteur, RedirectAttributes flash) {
        try {
            service.envoyer(acteur, id, message);
        } catch (ErreurApplicative erreur) {
            flash.addFlashAttribute("erreur", erreur.getMessage());
        }
        return "redirect:/conversations/" + id;
    }

    /** Ce que le donneur peut faire, depuis la conversation, pour réserver l'objet à son interlocuteur. */
    private OptionsReservation optionsDeReservation(Conversation conversation, Acteur acteur) {
        Long interlocuteurId = conversation.interlocuteurDe(acteur.id()).getId();
        if (conversation.getLot() != null) {
            Lot lot = conversation.getLot();
            return new OptionsReservation("/lots/" + lot.getId() + "/reservation",
                    conversation.estDonneur(acteur.id()) && permissionsLot.peutReserver(acteur, lot),
                    permissionsLot.peutAnnulerReservation(acteur, lot),
                    lot.estBeneficiaire(conversation.getDemandeur().getId()), interlocuteurId);
        }
        Annonce annonce = conversation.getAnnonce();
        return new OptionsReservation("/annonces/" + annonce.getId() + "/reservation",
                conversation.estDonneur(acteur.id()) && permissionsAnnonce.peutReserver(acteur, annonce),
                permissionsAnnonce.peutAnnulerReservation(acteur, annonce),
                annonce.estBeneficiaire(conversation.getDemandeur().getId()), interlocuteurId);
    }

    public record OptionsReservation(String url, boolean reserver, boolean annuler, boolean reserveePourLeDemandeur,
                                     Long interlocuteurId) {
    }
}
