package fr.donetvous.lot.domaine;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Ligne de l'instantané figé d'un lot dissous : ce que contenait le lot à ce moment-là. */
@Embeddable
public record AnnonceArchivee(@Column(name = "annonce_id") Long annonceId, @Column(name = "titre") String titre) {
}
