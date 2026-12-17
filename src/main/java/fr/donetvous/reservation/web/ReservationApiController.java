package fr.donetvous.reservation.web;

import jakarta.validation.Valid;

import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import fr.donetvous.commun.http.Liens;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.reservation.application.ReservationService;
import fr.donetvous.reservation.application.ReservationService.Reservation;

/** Sous-ressource /annonces/{id}/reservation et /lots/{id}/reservation (privée, no-store). */
@RestController
@RequestMapping(produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
public class ReservationApiController {

    private final ReservationService service;

    public ReservationApiController(ReservationService service) {
        this.service = service;
    }

    /** GET /moi/reservations : réservations reçues et accordées par le membre (privé, no-store). */
    @GetMapping("/moi/reservations")
    public ReservationsVue mesReservations(Acteur acteur) {
        return ReservationsVue.de(service.mesReservations(acteur));
    }

    /** GET /annonces/{id}/reservation : 404 pour qui n'est pas concerné. */
    @GetMapping("/annonces/{id}/reservation")
    public EntityModel<Reservation> consulterAnnonce(@PathVariable Long id, Acteur acteur) {
        return modele(service.consulterAnnonce(acteur, id), "/annonces/{id}");
    }

    /** PUT /annonces/{id}/reservation avec {"beneficiaire": id} : idempotent. */
    @PutMapping(value = "/annonces/{id}/reservation", consumes = MediaType.APPLICATION_JSON_VALUE)
    public EntityModel<Reservation> reserverAnnonce(@PathVariable Long id, @Valid @RequestBody DemandeReservation corps,
                                                    Acteur acteur) {
        return modele(service.reserverAnnonce(acteur, id, corps.beneficiaire()), "/annonces/{id}");
    }

    /** DELETE /annonces/{id}/reservation : 204. */
    @DeleteMapping("/annonces/{id}/reservation")
    public ResponseEntity<Void> annulerAnnonce(@PathVariable Long id, Acteur acteur) {
        service.annulerAnnonce(acteur, id);
        return ResponseEntity.noContent().build();
    }

    /** GET /lots/{id}/reservation : 404 pour qui n'est pas concerné. */
    @GetMapping("/lots/{id}/reservation")
    public EntityModel<Reservation> consulterLot(@PathVariable Long id, Acteur acteur) {
        return modele(service.consulterLot(acteur, id), "/lots/{id}");
    }

    /** PUT /lots/{id}/reservation avec {"beneficiaire": id} : idempotent. */
    @PutMapping(value = "/lots/{id}/reservation", consumes = MediaType.APPLICATION_JSON_VALUE)
    public EntityModel<Reservation> reserverLot(@PathVariable Long id, @Valid @RequestBody DemandeReservation corps,
                                                Acteur acteur) {
        return modele(service.reserverLot(acteur, id, corps.beneficiaire()), "/lots/{id}");
    }

    /** DELETE /lots/{id}/reservation : 204. */
    @DeleteMapping("/lots/{id}/reservation")
    public ResponseEntity<Void> annulerLot(@PathVariable Long id, Acteur acteur) {
        service.annulerLot(acteur, id);
        return ResponseEntity.noContent().build();
    }

    private static EntityModel<Reservation> modele(Reservation reservation, String cheminSujet) {
        return EntityModel.of(reservation)
                .add(Liens.vers("self", cheminSujet + "/reservation", reservation.sujetId()))
                .add(Liens.vers(reservation.sujet(), cheminSujet, reservation.sujetId()))
                .add(Liens.vers("beneficiaire", "/utilisateurs/{id}", reservation.beneficiaireId()));
    }
}
