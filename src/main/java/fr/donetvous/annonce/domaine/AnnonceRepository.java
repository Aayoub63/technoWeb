package fr.donetvous.annonce.domaine;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import fr.donetvous.compte.domaine.StatutCompte;

/** Pas de suppression : le retrait d'une annonce est logique (statut RETIREE). */
public interface AnnonceRepository extends Repository<Annonce, Long>, JpaSpecificationExecutor<Annonce> {

    Annonce save(Annonce annonce);

    Optional<Annonce> findById(Long id);

    List<Annonce> findByIdIn(Collection<Long> ids);

    List<Annonce> findByLotIdOrderByIdAsc(Long lotId);

    List<Annonce> findByLotIdInOrderByIdAsc(Collection<Long> lotIds);

    Page<Annonce> findByAuteurIdOrderByDatePublicationDesc(Long auteurId, Pageable pageable);

    Page<Annonce> findAllByOrderByDatePublicationDesc(Pageable pageable);

    Page<Annonce> findByVisibiliteOrderByDatePublicationDesc(Visibilite visibilite, Pageable pageable);

    long countByAuteurId(Long auteurId);

    long countByAuteurIdAndDisponibiliteIn(Long auteurId, Collection<Disponibilite> disponibilites);

    List<Annonce> findByBeneficiaireIdAndDisponibiliteOrderByDateReservationDesc(Long beneficiaireId, Disponibilite disponibilite);

    List<Annonce> findByAuteurIdAndDisponibiliteAndLotIdIsNullOrderByDateReservationDesc(Long auteurId, Disponibilite disponibilite);

    /** Nombre d'annonces disponibles et publiques par catégorie (mêmes conditions que la recherche publique). */
    @Query("""
            select a.categorie, count(a) from Annonce a
            where a.visibilite = :visible and a.disponibilite = :disponible and a.auteur.statut = :actif
            group by a.categorie""")
    List<Object[]> compterParCategorie(@Param("visible") Visibilite visible, @Param("disponible") Disponibilite disponible,
                                       @Param("actif") StatutCompte actif);

    List<Annonce> findByAuteurIdAndDisponibiliteAndVisibiliteAndLotIdIsNullOrderByDatePublicationDesc(
            Long auteurId, Disponibilite disponibilite, Visibilite visibilite);
}
