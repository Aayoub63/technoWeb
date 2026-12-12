package fr.donetvous.compte.domaine;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

/** N'expose que les opérations utiles : pas de suppression d'utilisateur. */
public interface UtilisateurRepository extends Repository<Utilisateur, Long> {

    Utilisateur save(Utilisateur utilisateur);

    Utilisateur saveAndFlush(Utilisateur utilisateur);

    Optional<Utilisateur> findById(Long id);

    Optional<Utilisateur> findByEmail(String email);

    boolean existsByEmail(String email);

    Page<Utilisateur> findAllByOrderByDateInscriptionDesc(Pageable pageable);

    Page<Utilisateur> findByStatutOrderByDateInscriptionDesc(StatutCompte statut, Pageable pageable);
}
