package fr.donetvous.messagerie.domaine;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import fr.donetvous.compte.domaine.Utilisateur;

/** Un message ne se modifie pas. Son auteur est un participant (vérifié par le service). */
@Entity
@Table(name = "message")
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conversation_id")
    private Conversation conversation;

    @ManyToOne
    @JoinColumn(name = "auteur_id")
    private Utilisateur auteur;

    private String contenu;

    private Instant dateEnvoi;

    protected Message() {
    }

    public Message(Conversation conversation, Utilisateur auteur, String contenu, Instant maintenant) {
        this.conversation = conversation;
        this.auteur = auteur;
        this.contenu = contenu.trim();
        this.dateEnvoi = maintenant;
    }

    public Long getId() {
        return id;
    }

    public Utilisateur getAuteur() {
        return auteur;
    }

    public String getContenu() {
        return contenu;
    }

    public Instant getDateEnvoi() {
        return dateEnvoi;
    }
}
