package fr.donetvous.compte.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import fr.donetvous.compte.application.CompteService;
import fr.donetvous.compte.domaine.Genre;

/** Le mot de passe : 12 caractères au moins, sans règle de composition (recommandations ANSSI et NIST). */
public class InscriptionFormulaire {

    @NotBlank(message = "L'email est obligatoire.")
    @Email(message = "Email invalide.")
    @Size(max = 254)
    private String email;

    @NotBlank(message = "Choisissez un nom affiché.")
    @Size(min = 2, max = 50, message = "Entre 2 et 50 caractères.")
    private String nomAffiche;

    @NotBlank(message = "Choisissez un mot de passe.")
    @Size(min = 12, max = 72, message = "Entre 12 et 72 caractères.")
    private String motDePasse;

    private Genre genre;

    /** Données d'inscription, prêtes à être transmises au service. */
    public CompteService.Inscription commande() {
        return new CompteService.Inscription(email, nomAffiche, motDePasse, genre);
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getNomAffiche() {
        return nomAffiche;
    }

    public void setNomAffiche(String nomAffiche) {
        this.nomAffiche = nomAffiche;
    }

    public Genre getGenre() {
        return genre;
    }

    public void setGenre(Genre genre) {
        this.genre = genre;
    }

    public String getMotDePasse() {
        return motDePasse;
    }

    public void setMotDePasse(String motDePasse) {
        this.motDePasse = motDePasse;
    }
}
