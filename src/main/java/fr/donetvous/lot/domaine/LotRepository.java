package fr.donetvous.lot.domaine;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import fr.donetvous.annonce.domaine.Visibilite;
import fr.donetvous.compte.domaine.StatutCompte;

public interface LotRepository extends Repository<Lot, Long> {

    Lot saveAndFlush(Lot lot);

    Optional<Lot> findById(Long id);

    /**
     * Chargement pour une modification de composition ou de statut : la version du lot est
     * incrémentée au commit même si seules ses annonces changent. Deux retraits simultanés
     * sur un lot de trois annonces ne peuvent donc pas le laisser avec une seule annonce.
     */
    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    @Query("select l from Lot l where l.id = :id")
    Optional<Lot> findPourModification(@Param("id") Long id);

    Page<Lot> findByDonneurIdOrderByDateCreationDesc(Long donneurId, Pageable pageable);

    List<Lot> findByBeneficiaireIdAndStatutOrderByDateReservationDesc(Long beneficiaireId, StatutLot statut);

    List<Lot> findByDonneurIdAndStatutOrderByDateReservationDesc(Long donneurId, StatutLot statut);

    /** Lots visibles publiquement : en cours, donneur actif, aucune annonce masquée. */
    @Query(value = """
            select l from Lot l
            where l.statut in :statuts and l.donneur.statut = :actif
              and not exists (select a.id from Annonce a where a.lotId = l.id and a.visibilite = :masquee)
            order by l.dateCreation desc""",
           countQuery = """
            select count(l) from Lot l
            where l.statut in :statuts and l.donneur.statut = :actif
              and not exists (select a.id from Annonce a where a.lotId = l.id and a.visibilite = :masquee)""")
    Page<Lot> visibles(@Param("statuts") Collection<StatutLot> statuts, @Param("actif") StatutCompte actif,
                       @Param("masquee") Visibilite masquee, Pageable pageable);
}
