package fr.donetvous.administration.domaine;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import fr.donetvous.compte.domaine.Utilisateur;

/** Entrée du journal de modération : écrite une fois, jamais modifiée ni supprimée. */
@Entity
@Table(name = "action_moderation")
public class ActionModeration {

    public enum Type {
        MASQUER("Masquage"),
        REAFFICHER("Rétablissement"),
        SUSPENDRE("Suspension"),
        REACTIVER("Réactivation");

        private final String libelle;

        Type(String libelle) {
            this.libelle = libelle;
        }

        public String getLibelle() {
            return libelle;
        }
    }

    public enum Cible {
        ANNONCE("Annonce"),
        UTILISATEUR("Compte");

        private final String libelle;

        Cible(String libelle) {
            this.libelle = libelle;
        }

        public String getLibelle() {
            return libelle;
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "admin_id")
    private Utilisateur admin;

    @Enumerated(EnumType.STRING)
    private Type type;

    @Enumerated(EnumType.STRING)
    private Cible cibleType;

    private Long cibleId;

    private String motif;

    private Instant dateAction;

    protected ActionModeration() {
    }

    public ActionModeration(Utilisateur admin, Type type, Cible cibleType, Long cibleId, String motif, Instant maintenant) {
        this.admin = admin;
        this.type = type;
        this.cibleType = cibleType;
        this.cibleId = cibleId;
        this.motif = motif;
        this.dateAction = maintenant;
    }

    public Long getId() {
        return id;
    }

    public Utilisateur getAdmin() {
        return admin;
    }

    public Type getType() {
        return type;
    }

    public Cible getCibleType() {
        return cibleType;
    }

    public Long getCibleId() {
        return cibleId;
    }

    public String getMotif() {
        return motif;
    }

    public Instant getDateAction() {
        return dateAction;
    }
}
