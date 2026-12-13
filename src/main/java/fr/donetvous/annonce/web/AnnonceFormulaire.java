package fr.donetvous.annonce.web;

import java.util.Set;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.Categorie;
import fr.donetvous.annonce.domaine.ContenuAnnonce;
import fr.donetvous.annonce.domaine.Etat;
import fr.donetvous.annonce.domaine.ModeRemise;

/** Formulaire HTML de création ou de modification. La version sert au contrôle de concurrence. */
public class AnnonceFormulaire {

    @NotBlank(message = "Le titre est obligatoire.")
    @Size(max = 100, message = "100 caractères au plus.")
    private String titre;

    @NotBlank(message = "La description est obligatoire.")
    @Size(max = 4000, message = "4000 caractères au plus.")
    private String description;

    @NotNull(message = "Choisissez une catégorie.")
    private Categorie categorie;

    @NotNull(message = "Choisissez l'état de l'objet.")
    private Etat etat;

    @NotBlank(message = "Choisissez un département.")
    private String departementCode;

    @Size(max = 80, message = "80 caractères au plus.")
    private String ville;

    @NotNull(message = "Choisissez un mode de remise.")
    private ModeRemise modeRemise;

    @Size(max = 400, message = "Liste de mots-clés trop longue.")
    private String motsCles;

    private Long version;

    /** Pré-remplit le formulaire de modification avec l'annonce et sa version. */
    public static AnnonceFormulaire depuis(Annonce annonce) {
        AnnonceFormulaire formulaire = new AnnonceFormulaire();
        formulaire.titre = annonce.getTitre();
        formulaire.description = annonce.getDescription();
        formulaire.categorie = annonce.getCategorie();
        formulaire.etat = annonce.getEtat();
        formulaire.departementCode = annonce.getDepartement().getCode();
        formulaire.ville = annonce.getVille();
        formulaire.modeRemise = annonce.getModeRemise();
        formulaire.motsCles = String.join(", ", annonce.getMotsCles());
        formulaire.version = annonce.getVersion();
        return formulaire;
    }

    public ContenuAnnonce contenu() {
        return new ContenuAnnonce(titre, description, categorie, etat, departementCode, ville, modeRemise,
                motsCles == null ? Set.of() : Set.of(motsCles));
    }

    public String getTitre() {
        return titre;
    }

    public void setTitre(String titre) {
        this.titre = titre;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Categorie getCategorie() {
        return categorie;
    }

    public void setCategorie(Categorie categorie) {
        this.categorie = categorie;
    }

    public Etat getEtat() {
        return etat;
    }

    public void setEtat(Etat etat) {
        this.etat = etat;
    }

    public String getDepartementCode() {
        return departementCode;
    }

    public void setDepartementCode(String departementCode) {
        this.departementCode = departementCode;
    }

    public String getVille() {
        return ville;
    }

    public void setVille(String ville) {
        this.ville = ville;
    }

    public ModeRemise getModeRemise() {
        return modeRemise;
    }

    public void setModeRemise(ModeRemise modeRemise) {
        this.modeRemise = modeRemise;
    }

    public String getMotsCles() {
        return motsCles;
    }

    public void setMotsCles(String motsCles) {
        this.motsCles = motsCles;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }
}
