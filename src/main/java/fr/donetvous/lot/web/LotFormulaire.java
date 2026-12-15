package fr.donetvous.lot.web;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Formulaire HTML de création d'un lot. */
public class LotFormulaire {

    @NotBlank(message = "Donnez un titre au lot.")
    @Size(max = 100, message = "100 caractères au plus.")
    private String titre;

    private List<Long> annonces;

    public String getTitre() {
        return titre;
    }

    public void setTitre(String titre) {
        this.titre = titre;
    }

    public List<Long> getAnnonces() {
        return annonces;
    }

    public void setAnnonces(List<Long> annonces) {
        this.annonces = annonces;
    }
}
