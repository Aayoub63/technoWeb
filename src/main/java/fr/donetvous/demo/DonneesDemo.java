package fr.donetvous.demo;

import java.util.List;
import java.util.Set;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import fr.donetvous.annonce.application.AnnonceService;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.Categorie;
import fr.donetvous.annonce.domaine.ContenuAnnonce;
import fr.donetvous.annonce.domaine.CriteresRecherche;
import fr.donetvous.annonce.domaine.Etat;
import fr.donetvous.annonce.domaine.ModeRemise;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.commun.securite.Role;
import fr.donetvous.compte.application.CompteService;
import fr.donetvous.compte.domaine.Genre;
import fr.donetvous.lot.application.LotService;
import fr.donetvous.messagerie.application.ConversationService;
import fr.donetvous.recherche.application.RechercheSauvegardeeService;

/**
 * Jeu de démonstration du profil dev uniquement (app.donnees-demo=true). Les comptes et les
 * annonces sont fictifs et présentés comme tels ; ils passent par les services, donc par les
 * mêmes règles métier que l'application.
 */
@Component
@Order(2)
@ConditionalOnProperty(name = "app.donnees-demo", havingValue = "true")
public class DonneesDemo implements ApplicationRunner {

    public static final String MOT_DE_PASSE = "demo-donetvous";

    private final CompteService comptes;
    private final AnnonceService annonces;
    private final LotService lots;
    private final RechercheSauvegardeeService recherches;
    private final ConversationService conversations;

    public DonneesDemo(CompteService comptes, AnnonceService annonces, LotService lots,
                       RechercheSauvegardeeService recherches, ConversationService conversations) {
        this.comptes = comptes;
        this.annonces = annonces;
        this.lots = lots;
        this.recherches = recherches;
        this.conversations = conversations;
    }

    @Override
    public void run(ApplicationArguments args) {
        Acteur alice = membre("alice@exemple.test", "Alice (démo)", Genre.FEMME);
        Acteur bruno = membre("bruno@exemple.test", "Bruno (démo)", Genre.HOMME);
        Acteur chloe = membre("chloe@exemple.test", "Chloé (démo)", null);

        recherches.creer(chloe, "Vélos dans le Puy-de-Dôme",
                CriteresRecherche.de(null, "63", null, null, null, List.of("velo")), true);

        Annonce velo = annonces.publier(alice, contenu("Vélo de ville", "Vélo 26 pouces, freins révisés et pneus récents.",
                Categorie.SPORT, Etat.BON, "63", "Clermont-Ferrand", ModeRemise.MAIN_PROPRE, "vélo", "sport"));
        Annonce casque = annonces.publier(alice, contenu("Casque de vélo", "Taille M, jamais tombé.",
                Categorie.SPORT, Etat.TRES_BON, "63", "Clermont-Ferrand", ModeRemise.ENVOI_POSSIBLE, "vélo", "sécurité"));
        Annonce antivol = annonces.publier(alice, contenu("Antivol en U", "Avec ses deux clés.",
                Categorie.SPORT, Etat.USAGE, "63", "Clermont-Ferrand", ModeRemise.ENVOI_POSSIBLE, "vélo"));
        annonces.publier(alice, contenu("Pull en laine taille M", "Pull écru tricoté main, porté quelques fois.",
                Categorie.VETEMENTS, Etat.TRES_BON, "63", "Riom", ModeRemise.ENVOI_POSSIBLE, "pull", "hiver"));
        annonces.publier(alice, contenu("Lampe de bureau articulée", "Ampoule LED fournie, bras orientable.",
                Categorie.DECORATION, Etat.BON, "63", "Clermont-Ferrand", ModeRemise.MAIN_PROPRE, "lampe", "bureau"));
        annonces.publier(bruno, contenu("Étagère en pin", "80 x 180 cm, 5 tablettes. À démonter sur place.",
                Categorie.MOBILIER, Etat.BON, "69", "Lyon", ModeRemise.MAIN_PROPRE, "meuble", "rangement"));
        annonces.publier(bruno, contenu("Lot de romans policiers", "Une vingtaine de livres de poche, bon état général.",
                Categorie.LIVRES, Etat.USAGE, "69", "Villeurbanne", ModeRemise.ENVOI_POSSIBLE, "livres", "polar"));
        annonces.publier(bruno, contenu("Chaise de bureau", "Réglable en hauteur, assise en tissu gris.",
                Categorie.MOBILIER, Etat.USAGE, "69", "Lyon", ModeRemise.MAIN_PROPRE, "chaise", "bureau"));
        annonces.publier(bruno, contenu("Écran 24 pouces", "Full HD, câble HDMI fourni. Un pixel mort dans un coin.",
                Categorie.HIGH_TECH, Etat.BON, "69", "Lyon", ModeRemise.MAIN_PROPRE, "écran", "informatique"));
        annonces.publier(bruno, contenu("Bandes dessinées jeunesse", "Douze albums, couvertures un peu usées.",
                Categorie.LIVRES, Etat.USAGE, "69", "Vénissieux", ModeRemise.ENVOI_POSSIBLE, "bd", "enfant"));
        annonces.publier(chloe, contenu("Cafetière italienne", "6 tasses, joint changé.",
                Categorie.CUISINE, Etat.TRES_BON, "75", "Paris", ModeRemise.ENVOI_POSSIBLE, "cuisine"));
        annonces.publier(chloe, contenu("Poussette pliable", "Légère, avec habillage pluie. Roues en bon état.",
                Categorie.ENFANTS, Etat.BON, "75", "Paris", ModeRemise.MAIN_PROPRE, "bébé", "poussette"));
        annonces.publier(chloe, contenu("Boîte de jeux de construction", "Environ 400 pièces, triées par couleur.",
                Categorie.ENFANTS, Etat.TRES_BON, "93", "Montreuil", ModeRemise.ENVOI_POSSIBLE, "jouets", "enfant"));
        annonces.publier(chloe, contenu("Service à vaisselle", "Six assiettes plates, six creuses et un plat.",
                Categorie.CUISINE, Etat.BON, "75", "Paris", ModeRemise.MAIN_PROPRE, "vaisselle"));
        annonces.publier(chloe, contenu("Veste de pluie enfant", "Taille 8 ans, imperméable, capuche amovible.",
                Categorie.VETEMENTS, Etat.NEUF, "75", "Paris", ModeRemise.ENVOI_POSSIBLE, "enfant", "pluie"));
        annonces.publier(chloe, contenu("Cadres photo assortis", "Cinq cadres en bois clair, de 10 x 15 à 30 x 40 cm.",
                Categorie.DECORATION, Etat.TRES_BON, "75", "Paris", ModeRemise.ENVOI_POSSIBLE, "cadre", "déco"));

        lots.creer(alice, "Équipement vélo complet", List.of(casque.getId(), antivol.getId()));
        conversations.contacterPourAnnonce(bruno, velo.getId(),
                "Bonjour, le vélo est-il toujours disponible ? Je peux passer samedi.");
    }

    private Acteur membre(String email, String nom, Genre genre) {
        return new Acteur(comptes.inscrire(new CompteService.Inscription(email, nom, MOT_DE_PASSE, genre)).getId(), Role.MEMBRE);
    }

    private static ContenuAnnonce contenu(String titre, String description, Categorie categorie, Etat etat, String departement,
                                          String ville, ModeRemise mode, String... motsCles) {
        return new ContenuAnnonce(titre, description, categorie, etat, departement, ville, mode, Set.of(motsCles));
    }
}
