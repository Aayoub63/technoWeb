package fr.donetvous.messagerie.domaine;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Les lectures sont limitées aux participants : une conversation d'autrui est introuvable. */
public interface ConversationRepository extends Repository<Conversation, Long> {

    Conversation save(Conversation conversation);

    @Query("select c from Conversation c where c.id = :id and (c.donneur.id = :utilisateurId or c.demandeur.id = :utilisateurId)")
    Optional<Conversation> findPourParticipant(@Param("id") Long id, @Param("utilisateurId") Long utilisateurId);

    @Query("select c from Conversation c where c.donneur.id = :utilisateurId or c.demandeur.id = :utilisateurId "
            + "order by c.dateDernierMessage desc")
    Page<Conversation> findDuParticipant(@Param("utilisateurId") Long utilisateurId, Pageable pageable);

    Optional<Conversation> findByAnnonceIdAndDemandeurId(Long annonceId, Long demandeurId);

    Optional<Conversation> findByLotIdAndDemandeurId(Long lotId, Long demandeurId);

    boolean existsByAnnonceIdAndDemandeurId(Long annonceId, Long demandeurId);

    boolean existsByLotIdAndDemandeurId(Long lotId, Long demandeurId);
}
