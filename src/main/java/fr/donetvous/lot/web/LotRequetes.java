package fr.donetvous.lot.web;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import fr.donetvous.lot.domaine.StatutLot;

/** Corps JSON acceptés par l'API des lots. */
public final class LotRequetes {

    private LotRequetes() {
    }

    public record Creation(@NotBlank @Size(max = 100) String titre, @NotNull @Size(min = 2) List<Long> annonces) {
    }

    public record Titre(@NotBlank @Size(max = 100) String titre) {
    }

    public record ChangementStatut(StatutLot statut) {
    }
}
