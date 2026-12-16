package fr.donetvous.recherche.application;

import java.time.Clock;
import java.time.Instant;

import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import fr.donetvous.annonce.application.ConsultationAnnonces;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.AnnoncePubliee;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.commun.http.Paginations;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.compte.domaine.StatutCompte;
import fr.donetvous.recherche.domaine.Notification;
import fr.donetvous.recherche.domaine.NotificationRepository;
import fr.donetvous.recherche.domaine.RechercheSauvegardee;
import fr.donetvous.recherche.domaine.RechercheSauvegardeeRepository;

@Service
public class NotificationService {

    private final NotificationRepository notifications;
    private final RechercheSauvegardeeRepository recherches;
    private final ConsultationAnnonces annonces;
    private final Clock horloge;

    public NotificationService(NotificationRepository notifications, RechercheSauvegardeeRepository recherches,
                               ConsultationAnnonces annonces, Clock horloge) {
        this.notifications = notifications;
        this.recherches = recherches;
        this.annonces = annonces;
        this.horloge = horloge;
    }

    /**
     * Écouteur synchrone de la publication (Observer) : il s'exécute dans la transaction de
     * publication (MANDATORY), donc l'annonce et ses notifications sont enregistrées ensemble.
     * Une modification d'annonce ne déclenche rien : seules les nouvelles annonces notifient.
     */
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void surAnnoncePubliee(AnnoncePubliee evenement) {
        Annonce annonce = annonces.trouver(evenement.annonceId());
        Instant maintenant = horloge.instant();
        for (RechercheSauvegardee recherche : recherches.candidates(annonce.auteurId(),
                annonce.codeDepartement(), annonce.getCategorie(), annonce.getEtat(), annonce.getModeRemise(), StatutCompte.ACTIF)) {
            if (recherche.criteres().correspond(annonce)) {
                notifications.save(new Notification(recherche, annonce, maintenant));
            }
        }
    }

    /** Notifications de l'acteur, les plus récentes d'abord, éventuellement seulement les non lues. */
    @Transactional(readOnly = true)
    public Page<Notification> lister(Acteur acteur, boolean nonLuesSeulement, Pageable pageable) {
        return nonLuesSeulement
                ? notifications.findByRechercheProprietaireIdAndLueFalseOrderByDateCreationDesc(acteur.id(), Paginations.sansTri(pageable))
                : notifications.findByRechercheProprietaireIdOrderByDateCreationDesc(acteur.id(), Paginations.sansTri(pageable));
    }

    @Transactional(readOnly = true)
    public long nombreNonLues(Acteur acteur) {
        return notifications.countByRechercheProprietaireIdAndLueFalse(acteur.id());
    }

    /** Marque une notification de l'acteur comme lue (404 si elle ne lui appartient pas). */
    @Transactional
    public Notification marquerLue(Acteur acteur, Long id) {
        Notification notification = notifications.findByIdAndRechercheProprietaireId(id, acteur.id())
                .orElseThrow(() -> new Erreurs.Introuvable("Notification introuvable."));
        notification.marquerLue();
        return notification;
    }

    @Transactional
    public int toutMarquerLu(Acteur acteur) {
        return notifications.toutMarquerLu(acteur.id());
    }
}
