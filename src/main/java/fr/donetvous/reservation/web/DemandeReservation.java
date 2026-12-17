package fr.donetvous.reservation.web;

import jakarta.validation.constraints.NotNull;

/** Corps JSON d'une demande de réservation. */
public record DemandeReservation(@NotNull Long beneficiaire) {
}
