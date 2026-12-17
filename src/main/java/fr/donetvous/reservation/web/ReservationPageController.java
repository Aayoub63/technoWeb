package fr.donetvous.reservation.web;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import fr.donetvous.commun.erreur.ErreurApplicative;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.commun.web.PageHtml;
import fr.donetvous.reservation.application.ReservationService;

/** Formulaires HTML : réserver depuis la conversation, annuler depuis la conversation ou l'annonce. */
@Controller
@PageHtml
public class ReservationPageController {

    private final ReservationService service;

    public ReservationPageController(ReservationService service) {
        this.service = service;
    }

    /** Page « Mes réservations ». */
    @GetMapping(value = "/moi/reservations", produces = MediaType.TEXT_HTML_VALUE)
    public String mesReservations(Acteur acteur, Model model) {
        model.addAttribute("reservations", ReservationsVue.de(service.mesReservations(acteur)));
        return "reservations/liste";
    }

    /** Réserve l'annonce pour l'interlocuteur, depuis la conversation, puis y revient. */
    @PutMapping(value = "/annonces/{id}/reservation", produces = MediaType.TEXT_HTML_VALUE)
    public String reserverAnnonce(@PathVariable Long id, @RequestParam Long beneficiaire, @RequestParam Long conversation,
                                  Acteur acteur, RedirectAttributes flash) {
        try {
            service.reserverAnnonce(acteur, id, beneficiaire);
            flash.addFlashAttribute("succes", "Annonce réservée pour votre interlocuteur.");
        } catch (ErreurApplicative erreur) {
            flash.addFlashAttribute("erreur", erreur.getMessage());
        }
        return "redirect:/conversations/" + conversation;
    }

    /** Annule la réservation d'une annonce, puis revient à l'annonce. */
    @DeleteMapping(value = "/annonces/{id}/reservation", produces = MediaType.TEXT_HTML_VALUE)
    public String annulerAnnonce(@PathVariable Long id, Acteur acteur, RedirectAttributes flash) {
        service.annulerAnnonce(acteur, id);
        flash.addFlashAttribute("succes", "Réservation annulée.");
        return "redirect:/annonces/" + id;
    }

    /** Réserve le lot pour l'interlocuteur, depuis la conversation, puis y revient. */
    @PutMapping(value = "/lots/{id}/reservation", produces = MediaType.TEXT_HTML_VALUE)
    public String reserverLot(@PathVariable Long id, @RequestParam Long beneficiaire, @RequestParam Long conversation,
                              Acteur acteur, RedirectAttributes flash) {
        try {
            service.reserverLot(acteur, id, beneficiaire);
            flash.addFlashAttribute("succes", "Lot réservé pour votre interlocuteur.");
        } catch (ErreurApplicative erreur) {
            flash.addFlashAttribute("erreur", erreur.getMessage());
        }
        return "redirect:/conversations/" + conversation;
    }

    /** Annule la réservation d'un lot, puis revient au lot. */
    @DeleteMapping(value = "/lots/{id}/reservation", produces = MediaType.TEXT_HTML_VALUE)
    public String annulerLot(@PathVariable Long id, Acteur acteur, RedirectAttributes flash) {
        service.annulerLot(acteur, id);
        flash.addFlashAttribute("succes", "Réservation annulée.");
        return "redirect:/lots/" + id;
    }
}
