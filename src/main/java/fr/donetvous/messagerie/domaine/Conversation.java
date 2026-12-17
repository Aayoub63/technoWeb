package fr.donetvous.messagerie.domaine;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.Disponibilite;
import fr.donetvous.compte.domaine.Utilisateur;
import fr.donetvous.lot.domaine.Lot;
import fr.donetvous.lot.domaine.StatutLot;

/**
 * Conversation entre le donneur et un demandeur, au sujet d'une annonce OU d'un lot.
 * Les contraintes SQL garantissent un seul sujet, un donneur égal à l'auteur du sujet,
 * deux participants distincts et une seule conversation par (sujet, demandeur).
 */
@Entity
@Table(name = "conversation")
public class Conversation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "annonce_id")
    private Annonce annonce;

    @ManyToOne
    @JoinColumn(name = "lot_id")
    private Lot lot;

    @ManyToOne
    @JoinColumn(name = "donneur_id")
    private Utilisateur donneur;

    @ManyToOne
    @JoinColumn(name = "demandeur_id")
    private Utilisateur demandeur;

    private Instant dateCreation;

    private Instant dateDernierMessage;

    private Instant dernierLuDonneur;

    private Instant dernierLuDemandeur;

    protected Conversation() {
    }

    /** Nouvelle conversation entre l'auteur de l'annonce et un demandeur. */
    public static Conversation surAnnonce(Annonce annonce, Utilisateur demandeur, Instant maintenant) {
        Conversation conversation = nouvelle(annonce.getAuteur(), demandeur, maintenant);
        conversation.annonce = annonce;
        return conversation;
    }

    /** Nouvelle conversation entre le donneur du lot et un demandeur. */
    public static Conversation surLot(Lot lot, Utilisateur demandeur, Instant maintenant) {
        Conversation conversation = nouvelle(lot.getDonneur(), demandeur, maintenant);
        conversation.lot = lot;
        return conversation;
    }

    private static Conversation nouvelle(Utilisateur donneur, Utilisateur demandeur, Instant maintenant) {
        Conversation conversation = new Conversation();
        conversation.donneur = donneur;
        conversation.demandeur = demandeur;
        conversation.dateCreation = maintenant;
        conversation.dateDernierMessage = maintenant;
        return conversation;
    }

    public boolean estParticipant(Long utilisateurId) {
        return donneur.getId().equals(utilisateurId) || demandeur.getId().equals(utilisateurId);
    }

    public boolean estDonneur(Long utilisateurId) {
        return donneur.getId().equals(utilisateurId);
    }

    /** L'autre participant de la conversation. */
    public Utilisateur interlocuteurDe(Long utilisateurId) {
        return estDonneur(utilisateurId) ? demandeur : donneur;
    }

    /** On n'écrit plus dans la conversation d'un lot dissous ou d'une annonce retirée. */
    public boolean estOuverte() {
        if (lot != null) {
            return lot.getStatut() != StatutLot.DISSOUS;
        }
        return annonce.getDisponibilite() != Disponibilite.RETIREE;
    }

    /** Met à jour la date du dernier message ; l'auteur l'a forcément lu. */
    public void messageEnvoye(Long auteurId, Instant maintenant) {
        dateDernierMessage = maintenant;
        marquerLuPar(auteurId, maintenant);
    }

    /** Retient jusqu'à quand ce participant a lu la conversation. */
    public void marquerLuPar(Long utilisateurId, Instant maintenant) {
        if (estDonneur(utilisateurId)) {
            dernierLuDonneur = maintenant;
        } else {
            dernierLuDemandeur = maintenant;
        }
    }

    /** Date de dernière lecture de ce participant (origine des temps s'il n'a jamais lu). */
    public Instant dernierLuPar(Long utilisateurId) {
        Instant dernierLu = estDonneur(utilisateurId) ? dernierLuDonneur : dernierLuDemandeur;
        return dernierLu == null ? Instant.EPOCH : dernierLu;
    }

    /** Titre de l'annonce ou du lot dont parle la conversation. */
    public String titreDuSujet() {
        return lot != null ? lot.getTitre() : annonce.getTitre();
    }

    public Long getId() {
        return id;
    }

    public Annonce getAnnonce() {
        return annonce;
    }

    public Lot getLot() {
        return lot;
    }

    public Utilisateur getDonneur() {
        return donneur;
    }

    public Utilisateur getDemandeur() {
        return demandeur;
    }

    public Instant getDateCreation() {
        return dateCreation;
    }

    public Instant getDateDernierMessage() {
        return dateDernierMessage;
    }
}
