package fr.donetvous.compte.web;

import java.util.Locale;

import fr.donetvous.commun.securite.Role;
import fr.donetvous.compte.domaine.Genre;
import fr.donetvous.compte.domaine.Utilisateur;

/** Représentation du compte connecté (/moi). */
public record CompteVue(Long id, String email, String nomAffiche, Role role, Genre genre) {

    /** Fichier d'avatar du bandeau : le genre déclaré, sinon un avatar neutre. */
    public String avatar() {
        return genre == null ? "neutre" : genre.name().toLowerCase(Locale.ROOT);
    }

    public static CompteVue de(Utilisateur utilisateur) {
        return new CompteVue(utilisateur.getId(), utilisateur.getEmail(), utilisateur.getNomAffiche(),
                utilisateur.getRole(), utilisateur.getGenre());
    }
}
