package fr.donetvous.compte.web;

import java.time.Instant;

import org.springframework.hateoas.server.core.Relation;

/** Représentation publique d'un membre : jamais son email. */
@Relation(itemRelation = "utilisateur")
public record ProfilVue(Long id, String nomAffiche, Instant membreDepuis) {
}
