package fr.donetvous.favori.domaine;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.compte.domaine.Utilisateur;

@Entity
@Table(name = "favori")
public class Favori {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "utilisateur_id")
    private Utilisateur utilisateur;

    @ManyToOne
    @JoinColumn(name = "annonce_id")
    private Annonce annonce;

    private Instant dateAjout;

    protected Favori() {
    }

    public Favori(Utilisateur utilisateur, Annonce annonce, Instant maintenant) {
        this.utilisateur = utilisateur;
        this.annonce = annonce;
        this.dateAjout = maintenant;
    }

    public Long getId() {
        return id;
    }

    public Utilisateur getUtilisateur() {
        return utilisateur;
    }

    public Annonce getAnnonce() {
        return annonce;
    }

    public Instant getDateAjout() {
        return dateAjout;
    }
}
