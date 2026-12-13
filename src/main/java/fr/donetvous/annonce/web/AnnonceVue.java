package fr.donetvous.annonce.web;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.springframework.hateoas.server.core.Relation;

import fr.donetvous.annonce.domaine.Categorie;
import fr.donetvous.annonce.domaine.Disponibilite;
import fr.donetvous.annonce.domaine.Etat;
import fr.donetvous.annonce.domaine.ModeRemise;
import fr.donetvous.annonce.domaine.Visibilite;

/**
 * Représentation d'une annonce (HTML et HAL). Le motif de masquage et le bénéficiaire
 * ne sont renseignés que pour les personnes concernées.
 */
@Relation(itemRelation = "annonce", collectionRelation = "annonces")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AnnonceVue(Long id, String titre, String description, Categorie categorie, Etat etat, String etatLibelle,
                         Disponibilite disponibilite, Visibilite visibilite, String motifMasquage,
                         String departementCode, String departementNom, String ville, ModeRemise modeRemise,
                         List<String> motsCles, Instant datePublication, Instant dateModification,
                         Long auteurId, String auteurNom, Long lotId, String beneficiaireNom) {
}
