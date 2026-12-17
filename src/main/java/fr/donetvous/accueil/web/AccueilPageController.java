package fr.donetvous.accueil.web;

import java.util.Map;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import fr.donetvous.annonce.application.ConsultationAnnonces;
import fr.donetvous.annonce.domaine.Categorie;
import fr.donetvous.annonce.web.AnnonceAssembleur;
import fr.donetvous.commun.http.PolitiqueCache;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.commun.web.PageHtml;
import fr.donetvous.favori.application.FavoriService;
import fr.donetvous.messagerie.application.ConversationService;
import fr.donetvous.recherche.application.NotificationService;

/**
 * Page d'accueil HTML. Un visiteur voit la présentation de la plateforme et les annonces publiques ;
 * un membre voit en plus son activité. Aucune donnée personnelle n'est affichée à un visiteur.
 * Le module ne sert qu'à cette page : il lit les autres modules, aucun ne dépend de lui.
 */
@Controller
@PageHtml
public class AccueilPageController {

    private static final int ANNONCES_RECENTES = 8;

    private final ConsultationAnnonces annonces;
    private final AnnonceAssembleur assembleur;
    private final FavoriService favoris;
    private final NotificationService notifications;
    private final ConversationService conversations;

    public AccueilPageController(ConsultationAnnonces annonces, AnnonceAssembleur assembleur, FavoriService favoris,
                                 NotificationService notifications, ConversationService conversations) {
        this.annonces = annonces;
        this.assembleur = assembleur;
        this.favoris = favoris;
        this.notifications = notifications;
        this.conversations = conversations;
    }

    @GetMapping(value = "/", produces = MediaType.TEXT_HTML_VALUE)
    public String accueil(Acteur acteur, Model model, HttpServletResponse reponse) {
        model.addAttribute("recentes", annonces.dernieresDisponibles(ANNONCES_RECENTES).stream()
                .map(annonce -> assembleur.vue(annonce, acteur)).toList());
        Map<Categorie, Long> parCategorie = annonces.nombreParCategorie();
        model.addAttribute("categories", parCategorie);
        model.addAttribute("totalDisponibles", parCategorie.values().stream().mapToLong(Long::longValue).sum());
        if (acteur.estMembre()) {
            model.addAttribute("activite", new Activite(annonces.nombreEnCours(acteur), conversations.totalNonLus(acteur),
                    notifications.nombreNonLues(acteur), favoris.nombre(acteur)));
        }
        PolitiqueCache.pagePublique(reponse, acteur, PolitiqueCache.COLLECTION);
        return "accueil";
    }

    public record Activite(long annoncesEnCours, long messagesNonLus, long notificationsNonLues, long favoris) {
    }
}
