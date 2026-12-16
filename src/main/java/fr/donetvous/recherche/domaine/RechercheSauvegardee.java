package fr.donetvous.recherche.domaine;

import java.time.Instant;
import java.util.LinkedHashSet;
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

import fr.donetvous.annonce.domaine.Categorie;
import fr.donetvous.annonce.domaine.CriteresRecherche;
import fr.donetvous.annonce.domaine.Departement;
import fr.donetvous.annonce.domaine.Etat;
import fr.donetvous.annonce.domaine.ModeRemise;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.compte.domaine.Utilisateur;

@Entity
@Table(name = "recherche_sauvegardee")
public class RechercheSauvegardee {

    private static final int LONGUEUR_MAXIMALE_NOM = 80;
    private static final int LONGUEUR_MAXIMALE_TEXTE = 100;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "proprietaire_id")
    private Utilisateur proprietaire;

    private String nom;

    private String texte;

    @ManyToOne
    @JoinColumn(name = "departement_code")
    private Departement departement;

    @Enumerated(EnumType.STRING)
    private Categorie categorie;

    @Enumerated(EnumType.STRING)
    private Etat etat;

    @Enumerated(EnumType.STRING)
    private ModeRemise modeRemise;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "recherche_mot_cle", joinColumns = @JoinColumn(name = "recherche_id"))
    @Column(name = "mot_cle")
    private Set<String> motsCles = new LinkedHashSet<>();

    private boolean notificationsActives;

    private Instant dateCreation;

    @Version
    private long version;

    protected RechercheSauvegardee() {
    }

    /** Nouvelle recherche sauvegardée (422 si elle n'a aucun critère). */
    public static RechercheSauvegardee creer(Utilisateur proprietaire, String nom, CriteresRecherche criteres,
                                             Departement departement, boolean notificationsActives, Instant maintenant) {
        RechercheSauvegardee recherche = new RechercheSauvegardee();
        recherche.proprietaire = proprietaire;
        recherche.dateCreation = maintenant;
        recherche.redefinir(nom, criteres, departement, notificationsActives);
        return recherche;
    }

    /** Remplace le nom, les critères et le choix des notifications. */
    public void redefinir(String nouveauNom, CriteresRecherche criteres, Departement nouveauDepartement, boolean alertes) {
        if (criteres.estVide()) {
            throw new Erreurs.Invalide("Une recherche sauvegardée doit avoir au moins un critère.");
        }
        String nomNettoye = nouveauNom == null ? "" : nouveauNom.trim();
        if (nomNettoye.isEmpty() || nomNettoye.length() > LONGUEUR_MAXIMALE_NOM) {
            throw new Erreurs.Invalide("Le nom d'une recherche compte entre 1 et " + LONGUEUR_MAXIMALE_NOM + " caractères.");
        }
        if (criteres.texte() != null && criteres.texte().length() > LONGUEUR_MAXIMALE_TEXTE) {
            throw new Erreurs.Invalide("Le texte recherché ne peut pas dépasser " + LONGUEUR_MAXIMALE_TEXTE + " caractères.");
        }
        nom = nomNettoye;
        texte = criteres.texte();
        departement = nouveauDepartement;
        categorie = criteres.categorie();
        etat = criteres.etat();
        modeRemise = criteres.modeRemise();
        motsCles.clear();
        motsCles.addAll(criteres.motsCles());
        notificationsActives = alertes;
    }

    public void changerNotifications(boolean actives) {
        notificationsActives = actives;
    }

    /** Critères de la recherche, sous la même forme que ceux de la recherche d'annonces. */
    public CriteresRecherche criteres() {
        return new CriteresRecherche(texte, departement == null ? null : departement.getCode(), categorie, etat, modeRemise,
                motsCles, null, false);
    }

    public Long getId() {
        return id;
    }

    public Utilisateur getProprietaire() {
        return proprietaire;
    }

    public String getNom() {
        return nom;
    }

    public boolean isNotificationsActives() {
        return notificationsActives;
    }

    public Instant getDateCreation() {
        return dateCreation;
    }

    public long getVersion() {
        return version;
    }
}
