package fr.donetvous.recherche.web;

import java.time.Instant;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.server.core.Relation;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;

import fr.donetvous.annonce.domaine.Categorie;
import fr.donetvous.annonce.domaine.CriteresRecherche;
import fr.donetvous.annonce.domaine.Disponibilite;
import fr.donetvous.annonce.domaine.Etat;
import fr.donetvous.annonce.domaine.ModeRemise;
import fr.donetvous.commun.http.Liens;
import fr.donetvous.recherche.domaine.Notification;
import fr.donetvous.recherche.domaine.RechercheSauvegardee;

/** Représentations et corps de requête du module recherche. */
public final class RechercheVues {

    private RechercheVues() {
    }

    @Relation(itemRelation = "recherche", collectionRelation = "recherches")
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    public record RechercheVue(Long id, String nom, String texte, String departement, Categorie categorie, Etat etat, ModeRemise modeRemise,
                               List<String> motsCles, boolean notificationsActives, Instant dateCreation, String urlResultats) {
    }

    @Relation(itemRelation = "notification", collectionRelation = "notifications")
    public record NotificationVue(Long id, Instant dateCreation, boolean lue, String recherche, Long annonceId,
                                  String annonceTitre, boolean annonceDisponible) {
    }

    public record RechercheRequete(@NotBlank @Size(max = 80) String nom, @Size(max = 100) String texte,
                                   @Size(max = 3) String departement, Categorie categorie, Etat etat, ModeRemise modeRemise,
                                   @Size(max = 10) List<@NotNull @Size(max = 30) String> motsCles, Boolean notificationsActives) {

        /** Critères de la requête, prêts à être transmis au service. */
        public CriteresRecherche criteres() {
            return CriteresRecherche.de(texte, departement, categorie, etat, modeRemise, motsCles);
        }

        /** Notifications actives sauf si le client demande explicitement false. */
        public boolean alertes() {
            return !Boolean.FALSE.equals(notificationsActives);
        }
    }

    public record ChangementAlertes(Boolean notificationsActives) {
    }

    public record ChangementLecture(Boolean lue) {
    }

    /** Représentation d'une recherche sauvegardée, avec l'URL de ses résultats. */
    public static RechercheVue vue(RechercheSauvegardee recherche) {
        CriteresRecherche criteres = recherche.criteres();
        return new RechercheVue(recherche.getId(), recherche.getNom(), criteres.texte(), criteres.departementCode(),
                criteres.categorie(), criteres.etat(), criteres.modeRemise(), criteres.motsCles().stream().sorted().toList(),
                recherche.isNotificationsActives(), recherche.getDateCreation(), urlResultats(criteres));
    }

    /** Modèle HAL d'une recherche, avec le lien vers ses résultats. */
    public static EntityModel<RechercheVue> modele(RechercheSauvegardee recherche) {
        RechercheVue vue = vue(recherche);
        return EntityModel.of(vue)
                .add(Liens.vers("self", "/moi/recherches/{id}", recherche.getId()))
                .add(Link.of(vue.urlResultats(), "resultats"))
                .add(Liens.vers("notifications", "/moi/notifications"));
    }

    /** Représentation d'une notification ; le titre est masqué si l'annonce n'est plus consultable. */
    public static NotificationVue vue(Notification notification) {
        return new NotificationVue(notification.getId(), notification.getDateCreation(), notification.isLue(),
                notification.getRecherche().getNom(), notification.getAnnonce().getId(),
                notification.getAnnonce().estConsultablePubliquement() ? notification.getAnnonce().getTitre() : "Annonce indisponible",
                notification.getAnnonce().estConsultablePubliquement()
                        && notification.getAnnonce().getDisponibilite() != Disponibilite.DONNEE);
    }

    /** Modèle HAL d'une notification, avec les liens vers l'annonce et la recherche. */
    public static EntityModel<NotificationVue> modele(Notification notification) {
        return EntityModel.of(vue(notification))
                .add(Liens.vers("self", "/moi/notifications/{id}", notification.getId()))
                .add(Liens.vers("annonce", "/annonces/{id}", notification.getAnnonce().getId()))
                .add(Liens.vers("recherche", "/moi/recherches/{id}", notification.getRecherche().getId()));
    }

    /** Lien hypermédia vers les résultats : exactement les mêmes critères que la recherche d'annonces. */
    static String urlResultats(CriteresRecherche criteres) {
        UriComponentsBuilder uri = ServletUriComponentsBuilder.fromCurrentContextPath().path("/annonces");
        if (criteres.texte() != null) {
            uri.queryParam("q", criteres.texte());
        }
        if (criteres.departementCode() != null) {
            uri.queryParam("departement", criteres.departementCode());
        }
        if (criteres.categorie() != null) {
            uri.queryParam("categorie", criteres.categorie());
        }
        if (criteres.etat() != null) {
            uri.queryParam("etat", criteres.etat());
        }
        if (criteres.modeRemise() != null) {
            uri.queryParam("modeRemise", criteres.modeRemise());
        }
        criteres.motsCles().stream().sorted().forEach(mot -> uri.queryParam("motCle", mot));
        return uri.encode().build().toUriString();
    }
}
