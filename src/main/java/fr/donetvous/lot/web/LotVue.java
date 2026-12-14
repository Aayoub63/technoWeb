package fr.donetvous.lot.web;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.springframework.hateoas.server.core.Relation;

import fr.donetvous.annonce.domaine.Categorie;
import fr.donetvous.annonce.domaine.Disponibilite;
import fr.donetvous.lot.domaine.AnnonceArchivee;
import fr.donetvous.lot.domaine.StatutLot;

/** Représentation d'un lot. Un lot dissous montre l'instantané de sa composition. */
@Relation(itemRelation = "lot", collectionRelation = "lots")
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record LotVue(Long id, String titre, StatutLot statut, String statutLibelle, Long donneurId, String donneurNom,
                     Instant dateCreation, String beneficiaireNom, List<ElementLot> annonces,
                     List<AnnonceArchivee> compositionDissoute) {

    public record ElementLot(Long id, String titre, Categorie categorie, String etatLibelle, Disponibilite disponibilite) {
    }
}
