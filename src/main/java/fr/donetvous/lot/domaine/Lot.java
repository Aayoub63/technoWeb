package fr.donetvous.lot.domaine;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import jakarta.persistence.CollectionTable;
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

import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.compte.domaine.Utilisateur;

/**
 * Lot : regroupement d'au moins deux annonces d'un même donneur, pour un don groupé.
 * Le lot est la seule source de vérité de la réservation (bénéficiaire, date) ; le statut
 * est recopié sur ses annonces par le service, dans la même transaction.
 */
@Entity
@Table(name = "lot")
public class Lot {

    public static final int TAILLE_MINIMALE = 2;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String titre;

    @ManyToOne
    @JoinColumn(name = "donneur_id")
    private Utilisateur donneur;

    @Enumerated(EnumType.STRING)
    private StatutLot statut;

    @ManyToOne
    @JoinColumn(name = "beneficiaire_id")
    private Utilisateur beneficiaire;

    private Instant dateReservation;

    private Instant dateCreation;

    private Instant dateModification;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "lot_composition_dissoute", joinColumns = @JoinColumn(name = "lot_id"))
    private List<AnnonceArchivee> compositionDissoute = new ArrayList<>();

    @Version
    private long version;

    protected Lot() {
    }

    /** Nouveau lot disponible. Le titre est validé ici, quel que soit le client. */
    public static Lot creer(Utilisateur donneur, String titre, Instant maintenant) {
        Lot lot = new Lot();
        lot.donneur = donneur;
        lot.titre = titreValide(titre);
        lot.statut = StatutLot.DISPONIBLE;
        lot.dateCreation = maintenant;
        lot.dateModification = maintenant;
        return lot;
    }

    /** Change le titre d'un lot en cours. */
    public void renommer(String nouveauTitre, Instant maintenant) {
        exigerEnCours();
        titre = titreValide(nouveauTitre);
        dateModification = maintenant;
    }

    /** Ajouter ou retirer une annonce n'est possible que sur un lot disponible. */
    public void exigerComposable() {
        if (statut != StatutLot.DISPONIBLE) {
            throw new Erreurs.Conflit("La composition d'un lot " + statut.getLibelle().toLowerCase() + " ne peut plus changer.");
        }
    }

    /** Réserve le lot pour un autre membre que le donneur. */
    public void reserverPour(Utilisateur personne, Instant maintenant) {
        if (statut != StatutLot.DISPONIBLE) {
            throw new Erreurs.Conflit("Seul un lot disponible peut être réservé.");
        }
        if (estDonneur(personne.getId())) {
            throw new Erreurs.Conflit("Vous ne pouvez pas vous réserver votre propre lot.");
        }
        beneficiaire = personne;
        dateReservation = maintenant;
        statut = StatutLot.RESERVE;
        dateModification = maintenant;
    }

    /** Annule la réservation : le lot redevient disponible. */
    public void annulerReservation(Instant maintenant) {
        if (statut != StatutLot.RESERVE) {
            throw new Erreurs.Conflit("Ce lot n'est pas réservé.");
        }
        beneficiaire = null;
        dateReservation = null;
        statut = StatutLot.DISPONIBLE;
        dateModification = maintenant;
    }

    public void marquerDonne(Instant maintenant) {
        exigerEnCours();
        statut = StatutLot.DONNE;
        dateModification = maintenant;
    }

    /**
     * Dissolution explicite : le lot garde un instantané de sa composition, pour que les
     * conversations qui le concernent restent compréhensibles.
     */
    public void dissoudre(List<Annonce> annonces, Instant maintenant) {
        if (statut != StatutLot.DISPONIBLE) {
            throw new Erreurs.Conflit("Seul un lot disponible peut être dissous (annulez d'abord la réservation).");
        }
        compositionDissoute.clear();
        annonces.forEach(annonce -> compositionDissoute.add(new AnnonceArchivee(annonce.getId(), annonce.getTitre())));
        statut = StatutLot.DISSOUS;
        dateModification = maintenant;
    }

    /** Le titre est validé par le domaine : quel que soit le client, HTML ou API. */
    private static String titreValide(String titre) {
        String nettoye = titre == null ? "" : titre.trim();
        if (nettoye.isEmpty() || nettoye.length() > 100) {
            throw new Erreurs.Invalide("Le titre d'un lot compte entre 1 et 100 caractères.");
        }
        return nettoye;
    }

    private void exigerEnCours() {
        if (!statut.estEnCours()) {
            throw new Erreurs.Conflit("Ce lot est " + statut.getLibelle().toLowerCase() + ".");
        }
    }

    public boolean estDonneur(Long utilisateurId) {
        return donneur.getId().equals(utilisateurId);
    }

    /** Vrai tant que le lot peut encore être donné (disponible ou réservé). */
    public boolean estEnCours() {
        return statut.estEnCours();
    }

    /** Vrai si le compte du donneur n'est pas suspendu. */
    public boolean donneurEstActif() {
        return donneur.estActif();
    }

    /** Vrai si l'utilisateur donné est le bénéficiaire de la réservation. */
    public boolean estBeneficiaire(Long utilisateurId) {
        return beneficiaire != null && beneficiaire.getId().equals(utilisateurId);
    }

    public Long getId() {
        return id;
    }

    public String getTitre() {
        return titre;
    }

    public Utilisateur getDonneur() {
        return donneur;
    }

    public StatutLot getStatut() {
        return statut;
    }

    public Utilisateur getBeneficiaire() {
        return beneficiaire;
    }

    public Instant getDateReservation() {
        return dateReservation;
    }

    public Instant getDateCreation() {
        return dateCreation;
    }

    public Instant getDateModification() {
        return dateModification;
    }

    public List<AnnonceArchivee> getCompositionDissoute() {
        return Collections.unmodifiableList(compositionDissoute);
    }

    public long getVersion() {
        return version;
    }
}
