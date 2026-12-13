package fr.donetvous.annonce.domaine;

import java.util.Locale;

/** Grand rayon de l'objet donné. Chaque catégorie a son illustration dans /img/categories/. */
public enum Categorie {
    MOBILIER("Mobilier"),
    LIVRES("Livres"),
    VETEMENTS("Vêtements"),
    CUISINE("Cuisine et électroménager"),
    ENFANTS("Enfants et jouets"),
    SPORT("Sport et loisirs"),
    HIGH_TECH("High-tech"),
    DECORATION("Maison et décoration"),
    AUTRE("Autres objets");

    private final String libelle;

    Categorie(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }

    /** Nom du fichier d'illustration, par exemple « high-tech ». */
    public String getIllustration() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
