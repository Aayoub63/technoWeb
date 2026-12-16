package fr.donetvous.recherche.domaine;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Toutes les lectures sont limitées au propriétaire de la recherche. */
public interface NotificationRepository extends Repository<Notification, Long> {

    Notification save(Notification notification);

    Optional<Notification> findByIdAndRechercheProprietaireId(Long id, Long proprietaireId);

    Page<Notification> findByRechercheProprietaireIdOrderByDateCreationDesc(Long proprietaireId, Pageable pageable);

    Page<Notification> findByRechercheProprietaireIdAndLueFalseOrderByDateCreationDesc(Long proprietaireId, Pageable pageable);

    long countByRechercheProprietaireIdAndLueFalse(Long proprietaireId);

    @Modifying
    @Query("update Notification n set n.lue = true where n.lue = false and n.recherche.id in "
            + "(select r.id from RechercheSauvegardee r where r.proprietaire.id = :proprietaireId)")
    int toutMarquerLu(@Param("proprietaireId") Long proprietaireId);
}
