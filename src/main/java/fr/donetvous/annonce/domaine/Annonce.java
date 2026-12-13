package fr.donetvous.annonce.domaine;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.compte.domaine.Utilisateur;

/**
 * Annonce : l'objet donné et sa publication. Les transitions passent toutes par des
 * méthodes métier qui protègent les invariants ; les contraintes SQL les doublent.
 * Le lot n'est connu que par son identifiant, pour que ce module ne dépende pas du module lot.
 */
@Entity
@Table(name = "annonce")
public class Annonce {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String titre;

    private String description;

    @Enumerated(EnumType.STRING)
    private Categorie categorie;

    @Enumerated(EnumType.STRING)
    private Etat etat;

    @Enumerated(EnumType.STRING)
    private Disponibilite disponibilite;

    @Enumerated(EnumType.STRING)
    private Visibilite visibilite;

    @ManyToOne
    @JoinColumn(name = "departement_code")
    private Departement departement;

    private String ville;

    @Enumerated(EnumType.STRING)
    private ModeRemise modeRemise;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "annonce_mot_cle", joinColumns = @JoinColumn(name = "annonce_id"))
    @Column(name = "mot_cle")
    private Set<String> motsCles = new LinkedHashSet<>();

    private Instant datePublication;

    private Instant dateModification;

    @ManyToOne
    @JoinColumn(name = "auteur_id")
    private Utilisateur auteur;

    private Long lotId;

    @ManyToOne
    @JoinColumn(name = "beneficiaire_id")
    private Utilisateur beneficiaire;

    private Instant dateReservation;

    private String motifMasquage;

    @Version
    private long version;

    protected Annonce() {
    }

    /** Crée une annonce disponible et visible ; la date de publication est fixée par le serveur. */
    public static Annonce publier(Utilisateur auteur, ContenuAnnonce contenu, Departement departement, Instant maintenant) {
        Annonce annonce = new Annonce();
        annonce.auteur = auteur;
        annonce.disponibilite = Disponibilite.DISPONIBLE;
        annonce.visibilite = Visibilite.VISIBLE;
        annonce.datePublication = maintenant;
        annonce.appliquer(contenu, departement, maintenant);
        return annonce;
    }

    /** Remplace le contenu. Impossible si l'annonce est donnée, retirée ou masquée (409). */
    public void modifier(ContenuAnnonce contenu, Departement departement, Instant maintenant) {
        exigerEnCours("modifiée");
        exigerVisible();
        appliquer(contenu, departement, maintenant);
    }

    /** Retrait logique de l'annonce ; une réservation en cours est annulée. Impossible dans un lot (409). */
    public void retirer(Instant maintenant) {
        exigerHorsLot();
        exigerEnCours("retirée");
        disponibilite = Disponibilite.RETIREE;
        beneficiaire = null;
        dateReservation = null;
        dateModification = maintenant;
    }

    /** Indique que l'objet a été donné ; le bénéficiaire éventuel est conservé. */
    public void marquerDonnee(Instant maintenant) {
        exigerHorsLot();
        exigerEnCours("donnée");
        exigerVisible();
        disponibilite = Disponibilite.DONNEE;
        dateModification = maintenant;
    }

    /** Réserve l'annonce pour un autre membre que l'auteur. Annonce disponible, visible et hors lot. */
    public void reserverPour(Utilisateur personne, Instant maintenant) {
        exigerHorsLot();
        exigerVisible();
        if (disponibilite != Disponibilite.DISPONIBLE) {
            throw new Erreurs.Conflit("Seule une annonce disponible peut être réservée.");
        }
        if (estAuteur(personne.getId())) {
            throw new Erreurs.Conflit("Vous ne pouvez pas vous réserver votre propre annonce.");
        }
        beneficiaire = personne;
        dateReservation = maintenant;
        disponibilite = Disponibilite.RESERVEE;
        dateModification = maintenant;
    }

    /** Annule la réservation : l'annonce redevient disponible. */
    public void annulerReservation(Instant maintenant) {
        exigerHorsLot();
        if (disponibilite != Disponibilite.RESERVEE) {
            throw new Erreurs.Conflit("Cette annonce n'est pas réservée.");
        }
        beneficiaire = null;
        dateReservation = null;
        disponibilite = Disponibilite.DISPONIBLE;
        dateModification = maintenant;
    }

    /** Masque l'annonce (modération) avec un motif ; la disponibilité ne change pas. */
    public void masquer(String motif, Instant maintenant) {
        if (visibilite == Visibilite.MASQUEE) {
            throw new Erreurs.Conflit("Cette annonce est déjà masquée.");
        }
        visibilite = Visibilite.MASQUEE;
        motifMasquage = motif;
        dateModification = maintenant;
    }

    public void reafficher(Instant maintenant) {
        if (visibilite == Visibilite.VISIBLE) {
            throw new Erreurs.Conflit("Cette annonce est déjà visible.");
        }
        visibilite = Visibilite.VISIBLE;
        motifMasquage = null;
        dateModification = maintenant;
    }

    /** Appelé uniquement par le module lot, dans la transaction qui modifie le lot. */
    public void rattacherAuLot(Long idLot, Instant maintenant) {
        if (lotId != null) {
            throw new Erreurs.Conflit("L'annonce « " + titre + " » appartient déjà à un lot.");
        }
        if (disponibilite != Disponibilite.DISPONIBLE || visibilite != Visibilite.VISIBLE) {
            throw new Erreurs.Conflit("L'annonce « " + titre + " » n'est pas disponible.");
        }
        lotId = idLot;
        dateModification = maintenant;
    }

    /** Appelé uniquement par le module lot. */
    public void detacherDuLot(Instant maintenant) {
        if (lotId == null) {
            throw new Erreurs.Conflit("Cette annonce n'appartient à aucun lot.");
        }
        lotId = null;
        dateModification = maintenant;
    }

    /** Le statut d'une annonce groupée est recopié depuis le lot, seule source de vérité. */
    public void appliquerStatutDuLot(Long idLot, Disponibilite statut, Instant maintenant) {
        if (!Objects.equals(lotId, idLot) || statut == Disponibilite.RETIREE) {
            throw new IllegalStateException("Statut de lot incohérent pour l'annonce " + id);
        }
        disponibilite = statut;
        dateModification = maintenant;
    }

    public boolean estAuteur(Long utilisateurId) {
        return auteur.getId().equals(utilisateurId);
    }

    public boolean estBeneficiaire(Long utilisateurId) {
        return beneficiaire != null && beneficiaire.getId().equals(utilisateurId);
    }

    public boolean estVisible() {
        return visibilite == Visibilite.VISIBLE;
    }

    public boolean estDansUnLot() {
        return lotId != null;
    }

    /** Vrai tant que l'annonce peut encore être donnée (disponible ou réservée). */
    public boolean estEnCours() {
        return disponibilite.estEnCours();
    }

    /** Identifiant de l'auteur. */
    public Long auteurId() {
        return auteur.getId();
    }

    /** Code du département de l'annonce, par exemple « 63 ». */
    public String codeDepartement() {
        return departement.getCode();
    }

    /** Consultable par tous : non masquée, non retirée, auteur actif. */
    public boolean estConsultablePubliquement() {
        return estVisible() && disponibilite != Disponibilite.RETIREE && auteur.estActif();
    }

    private void appliquer(ContenuAnnonce contenu, Departement nouveauDepartement, Instant maintenant) {
        titre = contenu.titre().trim();
        description = contenu.description().trim();
        categorie = contenu.categorie() == null ? Categorie.AUTRE : contenu.categorie();
        etat = contenu.etat();
        departement = nouveauDepartement;
        ville = contenu.ville() == null || contenu.ville().isBlank() ? null : contenu.ville().trim();
        modeRemise = contenu.modeRemise();
        motsCles.clear();
        motsCles.addAll(MotsCles.normaliser(contenu.motsCles()));
        dateModification = maintenant;
    }

    private void exigerEnCours(String action) {
        if (!disponibilite.estEnCours()) {
            throw new Erreurs.Conflit("Une annonce " + disponibilite.getLibelle().toLowerCase() + " ne peut plus être " + action + ".");
        }
    }

    private void exigerVisible() {
        if (visibilite == Visibilite.MASQUEE) {
            throw new Erreurs.Conflit("Cette annonce est masquée par la modération : vous pouvez seulement la retirer.");
        }
    }

    private void exigerHorsLot() {
        if (lotId != null) {
            throw new Erreurs.Conflit("Cette annonce fait partie d'un lot : retirez-la du lot ou agissez sur le lot entier.");
        }
    }

    public Long getId() {
        return id;
    }

    public String getTitre() {
        return titre;
    }

    public String getDescription() {
        return description;
    }

    public Categorie getCategorie() {
        return categorie;
    }

    public Etat getEtat() {
        return etat;
    }

    public Disponibilite getDisponibilite() {
        return disponibilite;
    }

    public Visibilite getVisibilite() {
        return visibilite;
    }

    public Departement getDepartement() {
        return departement;
    }

    public String getVille() {
        return ville;
    }

    public ModeRemise getModeRemise() {
        return modeRemise;
    }

    public Set<String> getMotsCles() {
        return Collections.unmodifiableSet(motsCles);
    }

    public Instant getDatePublication() {
        return datePublication;
    }

    public Instant getDateModification() {
        return dateModification;
    }

    public Utilisateur getAuteur() {
        return auteur;
    }

    public Long getLotId() {
        return lotId;
    }

    public Utilisateur getBeneficiaire() {
        return beneficiaire;
    }

    public Instant getDateReservation() {
        return dateReservation;
    }

    public String getMotifMasquage() {
        return motifMasquage;
    }

    public long getVersion() {
        return version;
    }
}
