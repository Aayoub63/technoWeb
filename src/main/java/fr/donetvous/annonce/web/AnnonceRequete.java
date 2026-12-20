package fr.donetvous.annonce.web;

import java.util.List;
import java.util.Set;

import com.fasterxml.jackson.annotation.JsonAlias;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import fr.donetvous.annonce.domaine.Categorie;
import fr.donetvous.annonce.domaine.ContenuAnnonce;
import fr.donetvous.annonce.domaine.Etat;
import fr.donetvous.annonce.domaine.ModeRemise;

/**
 * Corps JSON de création ou de remplacement d'une annonce. Seuls ces champs sont modifiables.
 * Le département accepte aussi le nom {@code departementCode} de la représentation : un client
 * peut renvoyer en PUT ce qu'il a lu en GET.
 * Sans catégorie, l'annonce est classée dans « Autres objets » (compatibilité avec les clients existants).
 */
public record AnnonceRequete(
        @NotBlank @Size(max = 100) String titre,
        @NotBlank @Size(max = 4000) String description,
        Categorie categorie,
        @NotNull Etat etat,
        @NotBlank @Size(max = 3) @JsonAlias("departementCode") String departement,
        @Size(max = 80) String ville,
        @NotNull ModeRemise modeRemise,
        @Size(max = 10) List<@NotNull @Size(max = 30) String> motsCles) {

    public ContenuAnnonce contenu() {
        return new ContenuAnnonce(titre, description, categorie, etat, departement, ville, modeRemise,
                motsCles == null ? Set.of() : Set.copyOf(motsCles));
    }
}
