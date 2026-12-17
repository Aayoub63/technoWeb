package fr.donetvous.messagerie.domaine;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface MessageRepository extends Repository<Message, Long> {

    Message save(Message message);

    Page<Message> findByConversationIdOrderByDateEnvoiAsc(Long conversationId, Pageable pageable);

    List<Message> findTop200ByConversationIdOrderByDateEnvoiDesc(Long conversationId);

    Optional<Message> findByIdAndConversationId(Long id, Long conversationId);

    /** Nombre de messages non lus par conversation, pour toute une page de conversations en une requête. */
    @Query("""
            select c.id, count(m) from Message m join m.conversation c
            where c.id in :ids and m.auteur.id <> :utilisateurId
              and m.dateEnvoi > coalesce(case when c.donneur.id = :utilisateurId then c.dernierLuDonneur
                                              else c.dernierLuDemandeur end, :origine)
            group by c.id""")
    List<Object[]> compterNonLus(@Param("ids") Collection<Long> ids, @Param("utilisateurId") Long utilisateurId,
                                 @Param("origine") Instant origine);

    /** Nombre total de messages non lus par l'utilisateur, toutes conversations confondues. */
    @Query("""
            select count(m) from Message m join m.conversation c
            where (c.donneur.id = :utilisateurId or c.demandeur.id = :utilisateurId) and m.auteur.id <> :utilisateurId
              and m.dateEnvoi > coalesce(case when c.donneur.id = :utilisateurId then c.dernierLuDonneur
                                              else c.dernierLuDemandeur end, :origine)""")
    long compterTousNonLus(@Param("utilisateurId") Long utilisateurId, @Param("origine") Instant origine);

    long countByConversationIdAndAuteurIdNotAndDateEnvoiAfter(Long conversationId, Long auteurId, Instant depuis);
}
