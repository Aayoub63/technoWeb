package fr.donetvous.recherche.domaine;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import fr.donetvous.annonce.domaine.Annonce;

/** Signale une nouvelle annonce correspondant à une recherche sauvegardée. Unique par (recherche, annonce). */
@Entity
@Table(name = "notification")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "recherche_id")
    private RechercheSauvegardee recherche;

    @ManyToOne
    @JoinColumn(name = "annonce_id")
    private Annonce annonce;

    private Instant dateCreation;

    private boolean lue;

    protected Notification() {
    }

    public Notification(RechercheSauvegardee recherche, Annonce annonce, Instant maintenant) {
        this.recherche = recherche;
        this.annonce = annonce;
        this.dateCreation = maintenant;
    }

    public void marquerLue() {
        lue = true;
    }

    public Long getId() {
        return id;
    }

    public RechercheSauvegardee getRecherche() {
        return recherche;
    }

    public Annonce getAnnonce() {
        return annonce;
    }

    public Instant getDateCreation() {
        return dateCreation;
    }

    public boolean isLue() {
        return lue;
    }
}
