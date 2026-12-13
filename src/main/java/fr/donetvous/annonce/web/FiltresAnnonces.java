package fr.donetvous.annonce.web;

import java.util.List;
import java.util.Set;

import fr.donetvous.annonce.domaine.Categorie;
import fr.donetvous.annonce.domaine.CriteresRecherche;
import fr.donetvous.annonce.domaine.Etat;
import fr.donetvous.annonce.domaine.ModeRemise;

/**
 * Paramètres de recherche de GET /annonces, identiques pour le HTML et l'API :
 * ?q=&departement=&categorie=&etat=&modeRemise=&motCle=&motCle=&auteur=&disponibles=true
 */
public record FiltresAnnonces(String q, String departement, Categorie categorie, Etat etat, ModeRemise modeRemise,
                              List<String> motCle, Long auteur, Boolean disponibles) {

    /** Traduit les paramètres de l'URL en critères de recherche. */
    public CriteresRecherche criteres() {
        return new CriteresRecherche(q, departement, categorie, etat, modeRemise,
                motCle == null ? Set.of() : Set.copyOf(motCle), auteur, Boolean.TRUE.equals(disponibles));
    }

    public boolean estVide() {
        return criteres().estVide() && auteur == null;
    }
}
