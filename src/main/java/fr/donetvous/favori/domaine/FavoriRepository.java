package fr.donetvous.favori.domaine;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

/** Toutes les requêtes sont limitées à l'utilisateur : impossible de lire les favoris d'un autre. */
public interface FavoriRepository extends Repository<Favori, Long> {

    Favori saveAndFlush(Favori favori);

    long countByUtilisateurId(Long utilisateurId);

    boolean existsByUtilisateurIdAndAnnonceId(Long utilisateurId, Long annonceId);

    long deleteByUtilisateurIdAndAnnonceId(Long utilisateurId, Long annonceId);

    Page<Favori> findByUtilisateurIdOrderByDateAjoutDesc(Long utilisateurId, Pageable pageable);
}
