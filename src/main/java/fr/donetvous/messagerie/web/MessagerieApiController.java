package fr.donetvous.messagerie.web;

import java.net.URI;
import java.util.Map;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedResourcesAssembler;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.commun.http.Liens;
import fr.donetvous.commun.http.TypesMedia;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.messagerie.application.ConversationService;
import fr.donetvous.messagerie.application.ConversationService.Ouverture;
import fr.donetvous.messagerie.domaine.Conversation;
import fr.donetvous.messagerie.domaine.Message;
import fr.donetvous.messagerie.web.MessagerieVues.ConversationVue;
import fr.donetvous.messagerie.web.MessagerieVues.MessageVue;

/**
 * API de la messagerie. Aucun en-tête de cache n'est posé : Spring Security écrit no-store,
 * car ce sont des données privées.
 */
@RestController
@RequestMapping(produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
public class MessagerieApiController {

    private final ConversationService service;
    private final PagedResourcesAssembler<Conversation> pagesConversations;
    private final PagedResourcesAssembler<Message> pagesMessages;

    public MessagerieApiController(ConversationService service, PagedResourcesAssembler<Conversation> pagesConversations,
                                   PagedResourcesAssembler<Message> pagesMessages) {
        this.service = service;
        this.pagesConversations = pagesConversations;
        this.pagesMessages = pagesMessages;
    }

    /** GET /moi/conversations : conversations avec leur nombre de non-lus. */
    @GetMapping("/moi/conversations")
    public PagedModel<EntityModel<ConversationVue>> lister(@PageableDefault Pageable pageable, Acteur acteur) {
        Page<Conversation> page = service.lister(acteur, pageable);
        Map<Long, Long> nonLus = service.nonLus(acteur, page.getContent());
        return pagesConversations.toModel(page, c -> MessagerieVues.modele(c, acteur, nonLus.get(c.getId())));
    }

    /** 201 pour une nouvelle conversation, 303 vers la conversation existante sinon (le message y est ajouté). */
    @PostMapping(value = "/annonces/{id}/conversations", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<EntityModel<ConversationVue>> contacterPourAnnonce(@PathVariable Long id,
            @Valid @RequestBody MessagerieVues.NouveauMessage corps, Acteur acteur) {
        return reponse(service.contacterPourAnnonce(acteur, id, corps.message()), acteur);
    }

    /** POST /lots/{id}/conversations : 201 pour une nouvelle conversation, 303 vers celle qui existe. */
    @PostMapping(value = "/lots/{id}/conversations", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<EntityModel<ConversationVue>> contacterPourLot(@PathVariable Long id,
            @Valid @RequestBody MessagerieVues.NouveauMessage corps, Acteur acteur) {
        return reponse(service.contacterPourLot(acteur, id, corps.message()), acteur);
    }

    /** GET /conversations/{id} : 404 pour qui n'y participe pas ; no-store. */
    @GetMapping("/conversations/{id}")
    public EntityModel<ConversationVue> consulter(@PathVariable Long id, Acteur acteur) {
        Conversation conversation = service.consulter(acteur, id);
        return MessagerieVues.modele(conversation, acteur, service.nonLus(acteur, conversation));
    }

    /** Marque la conversation comme lue : une action explicite, car un GET doit rester sans effet. */
    @PatchMapping(value = "/conversations/{id}", consumes = {TypesMedia.MERGE_PATCH, MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<Void> marquerLue(@PathVariable Long id, @RequestBody MessagerieVues.ChangementLecture corps,
                                           Acteur acteur) {
        if (!Boolean.TRUE.equals(corps.lu())) {
            throw new Erreurs.Invalide("Seul le passage à lu=true est possible.");
        }
        service.marquerLue(acteur, id);
        return ResponseEntity.noContent().build();
    }

    /** GET /conversations/{id}/messages : messages paginés, du plus ancien au plus récent. */
    @GetMapping("/conversations/{id}/messages")
    public PagedModel<EntityModel<MessageVue>> messages(@PathVariable Long id,
            @PageableDefault(size = 50, sort = "dateEnvoi", direction = Sort.Direction.ASC) Pageable pageable, Acteur acteur) {
        return pagesMessages.toModel(service.messages(acteur, id, pageable), m -> MessagerieVues.modele(id, m, acteur));
    }

    /** POST /conversations/{id}/messages : 201 avec Location vers le message. */
    @PostMapping(value = "/conversations/{id}/messages", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<EntityModel<MessageVue>> envoyer(@PathVariable Long id,
            @Valid @RequestBody MessagerieVues.NouveauMessage corps, Acteur acteur) {
        Message message = service.envoyer(acteur, id, corps.message());
        return ResponseEntity.created(URI.create(Liens.uri("/conversations/{c}/messages/{m}", id, message.getId())))
                .body(MessagerieVues.modele(id, message, acteur));
    }

    /** GET /conversations/{id}/messages/{messageId} : un message. */
    @GetMapping("/conversations/{id}/messages/{messageId}")
    public EntityModel<MessageVue> message(@PathVariable Long id, @PathVariable Long messageId, Acteur acteur) {
        return MessagerieVues.modele(id, service.message(acteur, id, messageId), acteur);
    }

    private ResponseEntity<EntityModel<ConversationVue>> reponse(Ouverture ouverture, Acteur acteur) {
        Conversation conversation = ouverture.conversation();
        URI uri = URI.create(Liens.uri("/conversations/{id}", conversation.getId()));
        if (!ouverture.nouvelle()) {
            return ResponseEntity.status(HttpStatus.SEE_OTHER).location(uri).build();
        }
        return ResponseEntity.created(uri).body(MessagerieVues.modele(conversation, acteur, 0));
    }
}
