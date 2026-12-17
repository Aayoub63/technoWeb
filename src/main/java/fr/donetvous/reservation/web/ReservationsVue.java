package fr.donetvous.reservation.web;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import fr.donetvous.reservation.application.ReservationService.MesReservations;

/** Page « Mes réservations » : ce qui m'est réservé, et ce que j'ai réservé pour d'autres. */
public record ReservationsVue(List<Element> recues, List<Element> accordees) {

    /** Une réservation vue par l'acteur ; « personne » est l'autre partie (donneur ou bénéficiaire). */
    public record Element(String sujet, Long id, String titre, String illustration, String personne, Instant date) {
    }

    static ReservationsVue de(MesReservations reservations) {
        List<Element> recues = new ArrayList<>();
        reservations.annoncesRecues().forEach(a -> recues.add(new Element("annonce", a.getId(), a.getTitre(),
                a.getCategorie().getIllustration(), a.getAuteur().getNomAffiche(), a.getDateReservation())));
        reservations.lotsRecus().forEach(l -> recues.add(new Element("lot", l.getId(), l.getTitre(), "lot",
                l.getDonneur().getNomAffiche(), l.getDateReservation())));

        List<Element> accordees = new ArrayList<>();
        reservations.annoncesAccordees().forEach(a -> accordees.add(new Element("annonce", a.getId(), a.getTitre(),
                a.getCategorie().getIllustration(), a.getBeneficiaire().getNomAffiche(), a.getDateReservation())));
        reservations.lotsAccordes().forEach(l -> accordees.add(new Element("lot", l.getId(), l.getTitre(), "lot",
                l.getBeneficiaire().getNomAffiche(), l.getDateReservation())));

        Comparator<Element> recentes = Comparator.comparing(Element::date).reversed();
        recues.sort(recentes);
        accordees.sort(recentes);
        return new ReservationsVue(recues, accordees);
    }
}
