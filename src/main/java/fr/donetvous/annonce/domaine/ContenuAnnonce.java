package fr.donetvous.annonce.domaine;

import java.util.Set;

/** Ce que l'auteur saisit ; le reste (dates, statuts, auteur) est fixé par le serveur. */
public record ContenuAnnonce(String titre, String description, Categorie categorie, Etat etat, String departementCode,
                             String ville, ModeRemise modeRemise, Set<String> motsCles) {
}
