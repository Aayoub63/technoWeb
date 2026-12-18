package fr.donetvous.administration.domaine;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

/** Journal en ajout seul : ni modification ni suppression (vérifié par un test d'architecture). */
public interface JournalModeration extends Repository<ActionModeration, Long> {

    ActionModeration save(ActionModeration action);

    Page<ActionModeration> findAllByOrderByDateActionDesc(Pageable pageable);

    Page<ActionModeration> findByCibleTypeAndCibleIdOrderByDateActionDesc(ActionModeration.Cible cibleType, Long cibleId,
                                                                          Pageable pageable);
}
