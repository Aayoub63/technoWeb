package fr.donetvous.messagerie.web;

import java.time.Instant;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.core.Relation;

import fr.donetvous.commun.http.Liens;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.lot.domaine.AnnonceArchivee;
import fr.donetvous.messagerie.domaine.Conversation;
import fr.donetvous.messagerie.domaine.Message;

public final class MessagerieVues {

    private MessagerieVues() {
    }

    @Relation(itemRelation = "conversation", collectionRelation = "conversations")
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    public record ConversationVue(Long id, String sujetType, Long sujetId, String sujetTitre, String sujetIllustration, String sujetStatut,
                                  Long interlocuteurId, String interlocuteurNom, boolean interlocuteurSuspendu,
                                  boolean donneur, boolean ouverte, long nonLus, Instant dateDernierMessage,
                                  List<AnnonceArchivee> compositionDissoute) {
    }

    @Relation(itemRelation = "message", collectionRelation = "messages")
    public record MessageVue(Long id, Long auteurId, String auteurNom, String contenu, Instant dateEnvoi, boolean deMoi) {
    }

    public record NouveauMessage(@NotBlank @Size(max = 2000) String message) {
    }

    public record ChangementLecture(Boolean lu) {
    }

    /** Représentation d'une conversation, vue par l'acteur. */
    public static ConversationVue vue(Conversation conversation, Acteur acteur, long nonLus) {
        boolean surLot = conversation.getLot() != null;
        var interlocuteur = conversation.interlocuteurDe(acteur.id());
        return new ConversationVue(conversation.getId(), surLot ? "LOT" : "ANNONCE",
                surLot ? conversation.getLot().getId() : conversation.getAnnonce().getId(),
                conversation.titreDuSujet(),
                surLot ? "lot" : conversation.getAnnonce().getCategorie().getIllustration(),
                surLot ? conversation.getLot().getStatut().getLibelle() : conversation.getAnnonce().getDisponibilite().getLibelle(),
                interlocuteur.getId(), interlocuteur.getNomAffiche(), !interlocuteur.estActif(),
                conversation.estDonneur(acteur.id()), conversation.estOuverte(), nonLus, conversation.getDateDernierMessage(),
                surLot ? conversation.getLot().getCompositionDissoute() : List.of());
    }

    /** Modèle HAL d'une conversation, avec ses messages, son sujet et l'interlocuteur. */
    public static EntityModel<ConversationVue> modele(Conversation conversation, Acteur acteur, long nonLus) {
        ConversationVue vue = vue(conversation, acteur, nonLus);
        EntityModel<ConversationVue> modele = EntityModel.of(vue)
                .add(Liens.vers("self", "/conversations/{id}", conversation.getId()))
                .add(Liens.vers("messages", "/conversations/{id}/messages", conversation.getId()))
                .add(Liens.vers("sujet", "LOT".equals(vue.sujetType()) ? "/lots/{id}" : "/annonces/{id}", vue.sujetId()))
                .add(Liens.vers("interlocuteur", "/utilisateurs/{id}", vue.interlocuteurId()));
        return modele;
    }

    /** Représentation d'un message ; deMoi indique s'il a été écrit par l'acteur. */
    public static MessageVue vue(Message message, Acteur acteur) {
        return new MessageVue(message.getId(), message.getAuteur().getId(), message.getAuteur().getNomAffiche(),
                message.getContenu(), message.getDateEnvoi(), acteur.est(message.getAuteur().getId()));
    }

    public static EntityModel<MessageVue> modele(Long conversationId, Message message, Acteur acteur) {
        return EntityModel.of(vue(message, acteur))
                .add(Liens.vers("self", "/conversations/{c}/messages/{m}", conversationId, message.getId()))
                .add(Liens.vers("conversation", "/conversations/{id}", conversationId));
    }
}
