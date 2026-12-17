package fr.donetvous.messagerie.application;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.donetvous.annonce.application.AnnoncePermissions;
import fr.donetvous.annonce.application.ConsultationAnnonces;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.commun.http.Paginations;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.compte.application.CompteService;
import fr.donetvous.compte.domaine.Utilisateur;
import fr.donetvous.lot.application.ConsultationLots;
import fr.donetvous.lot.application.LotPermissions;
import fr.donetvous.lot.domaine.Lot;
import fr.donetvous.messagerie.domaine.Conversation;
import fr.donetvous.messagerie.domaine.ConversationRepository;
import fr.donetvous.messagerie.domaine.Message;
import fr.donetvous.messagerie.domaine.MessageRepository;

/**
 * Messagerie interne. Seuls les deux participants lisent ou écrivent : une conversation
 * d'autrui répond 404, pour ne pas révéler son existence. L'administration n'y a pas accès.
 */
@Service
@Transactional
public class ConversationService {

    private static final int LONGUEUR_MAXIMALE_MESSAGE = 2000;

    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final ConsultationAnnonces annonces;
    private final AnnoncePermissions permissionsAnnonce;
    private final ConsultationLots lots;
    private final LotPermissions permissionsLot;
    private final CompteService comptes;
    private final Clock horloge;

    public ConversationService(ConversationRepository conversations, MessageRepository messages,
                               ConsultationAnnonces annonces, AnnoncePermissions permissionsAnnonce,
                               ConsultationLots lots, LotPermissions permissionsLot, CompteService comptes, Clock horloge) {
        this.conversations = conversations;
        this.messages = messages;
        this.annonces = annonces;
        this.permissionsAnnonce = permissionsAnnonce;
        this.lots = lots;
        this.permissionsLot = permissionsLot;
        this.comptes = comptes;
        this.horloge = horloge;
    }

    /** Ouvre la conversation, ou reprend celle qui existe déjà, et y dépose le premier message. */
    public Ouverture contacterPourAnnonce(Acteur acteur, Long annonceId, String contenu) {
        Annonce annonce = annonces.consulter(acteur, annonceId);
        if (annonce.estAuteur(acteur.id())) {
            throw new Erreurs.Conflit("Vous ne pouvez pas vous contacter vous-même au sujet de votre annonce.");
        }
        if (!permissionsAnnonce.peutContacter(acteur, annonce)) {
            throw new Erreurs.Conflit("Cette annonce n'est plus disponible.");
        }
        Optional<Conversation> existante = conversations.findByAnnonceIdAndDemandeurId(annonceId, acteur.id());
        Conversation conversation = existante.orElseGet(() ->
                conversations.save(Conversation.surAnnonce(annonce, comptes.exiger(acteur.id()), horloge.instant())));
        deposer(conversation, acteur, contenu);
        return new Ouverture(conversation, existante.isEmpty());
    }

    /** Ouvre la conversation sur un lot, ou reprend celle qui existe, et y dépose le message. */
    public Ouverture contacterPourLot(Acteur acteur, Long lotId, String contenu) {
        Lot lot = lots.consulter(acteur, lotId);
        if (lot.estDonneur(acteur.id())) {
            throw new Erreurs.Conflit("Vous ne pouvez pas vous contacter vous-même au sujet de votre lot.");
        }
        if (!permissionsLot.peutContacter(acteur, lot, lots.annoncesDe(lot))) {
            throw new Erreurs.Conflit("Ce lot n'est plus disponible.");
        }
        Optional<Conversation> existante = conversations.findByLotIdAndDemandeurId(lotId, acteur.id());
        Conversation conversation = existante.orElseGet(() ->
                conversations.save(Conversation.surLot(lot, comptes.exiger(acteur.id()), horloge.instant())));
        deposer(conversation, acteur, contenu);
        return new Ouverture(conversation, existante.isEmpty());
    }

    /** Ajoute un message ; 409 si la conversation est close ou l'interlocuteur suspendu. */
    public Message envoyer(Acteur acteur, Long conversationId, String contenu) {
        return deposer(exiger(acteur, conversationId), acteur, contenu);
    }

    /** Marque la conversation comme lue par l'acteur jusqu'à maintenant. */
    public void marquerLue(Acteur acteur, Long conversationId) {
        exiger(acteur, conversationId).marquerLuPar(acteur.id(), horloge.instant());
    }

    /** Conversation de l'acteur, ou 404 s'il n'y participe pas. */
    @Transactional(readOnly = true)
    public Conversation consulter(Acteur acteur, Long conversationId) {
        return exiger(acteur, conversationId);
    }

    /** Conversations de l'acteur, la plus récemment active d'abord. */
    @Transactional(readOnly = true)
    public Page<Conversation> lister(Acteur acteur, Pageable pageable) {
        return conversations.findDuParticipant(acteur.id(), Paginations.sansTri(pageable));
    }

    /** Messages d'une conversation, du plus ancien au plus récent (API paginée). */
    @Transactional(readOnly = true)
    public Page<Message> messages(Acteur acteur, Long conversationId, Pageable pageable) {
        exiger(acteur, conversationId);
        return messages.findByConversationIdOrderByDateEnvoiAsc(conversationId, Paginations.sansTri(pageable));
    }

    /** Les 200 derniers messages, du plus ancien au plus récent (affichage HTML). */
    @Transactional(readOnly = true)
    public List<Message> derniersMessages(Acteur acteur, Long conversationId) {
        exiger(acteur, conversationId);
        List<Message> recents = new ArrayList<>(messages.findTop200ByConversationIdOrderByDateEnvoiDesc(conversationId));
        Collections.reverse(recents);
        return recents;
    }

    /** Un message d'une conversation de l'acteur, ou 404. */
    @Transactional(readOnly = true)
    public Message message(Acteur acteur, Long conversationId, Long messageId) {
        exiger(acteur, conversationId);
        return messages.findByIdAndConversationId(messageId, conversationId)
                .orElseThrow(() -> new Erreurs.Introuvable("Message introuvable."));
    }

    /** Nombre de messages non lus par l'acteur dans une conversation. */
    @Transactional(readOnly = true)
    public long nonLus(Acteur acteur, Conversation conversation) {
        return messages.countByConversationIdAndAuteurIdNotAndDateEnvoiAfter(conversation.getId(), acteur.id(),
                conversation.dernierLuPar(acteur.id()));
    }

    /** Non-lus de plusieurs conversations en une seule requête (listes paginées). */
    @Transactional(readOnly = true)
    public Map<Long, Long> nonLus(Acteur acteur, Collection<Conversation> liste) {
        Map<Long, Long> resultat = new HashMap<>();
        liste.forEach(conversation -> resultat.put(conversation.getId(), 0L));
        if (!liste.isEmpty()) {
            for (Object[] ligne : messages.compterNonLus(resultat.keySet(), acteur.id(), Instant.EPOCH)) {
                resultat.put((Long) ligne[0], (Long) ligne[1]);
            }
        }
        return resultat;
    }

    /** Nombre total de messages non lus par l'acteur. */
    @Transactional(readOnly = true)
    public long totalNonLus(Acteur acteur) {
        return messages.compterTousNonLus(acteur.id(), Instant.EPOCH);
    }

    /** Une réservation n'est possible que pour quelqu'un qui a pris contact au sujet de l'annonce. */
    @Transactional(readOnly = true)
    public boolean aContacteSurAnnonce(Long demandeurId, Long annonceId) {
        return conversations.existsByAnnonceIdAndDemandeurId(annonceId, demandeurId);
    }

    /** Vrai si ce membre a déjà ouvert une conversation sur ce lot. */
    @Transactional(readOnly = true)
    public boolean aContacteSurLot(Long demandeurId, Long lotId) {
        return conversations.existsByLotIdAndDemandeurId(lotId, demandeurId);
    }

    private Message deposer(Conversation conversation, Acteur acteur, String contenu) {
        if (contenu == null || contenu.isBlank()) {
            throw new Erreurs.Invalide("Le message est vide.");
        }
        if (contenu.trim().length() > LONGUEUR_MAXIMALE_MESSAGE) {
            throw new Erreurs.Invalide("Un message ne peut pas dépasser " + LONGUEUR_MAXIMALE_MESSAGE + " caractères.");
        }
        if (!conversation.estOuverte()) {
            throw new Erreurs.Conflit("Cette conversation est close : le lot a été dissous ou l'annonce retirée.");
        }
        Utilisateur interlocuteur = conversation.interlocuteurDe(acteur.id());
        if (!interlocuteur.estActif()) {
            throw new Erreurs.Conflit("Le compte de votre interlocuteur est suspendu.");
        }
        Message message = messages.save(new Message(conversation, comptes.exiger(acteur.id()), contenu, horloge.instant()));
        conversation.messageEnvoye(acteur.id(), horloge.instant());
        return message;
    }

    private Conversation exiger(Acteur acteur, Long conversationId) {
        return conversations.findPourParticipant(conversationId, acteur.id())
                .orElseThrow(() -> new Erreurs.Introuvable("Conversation introuvable."));
    }

    public record Ouverture(Conversation conversation, boolean nouvelle) {
    }
}
