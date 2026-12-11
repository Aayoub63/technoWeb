package fr.donetvous.commun.securite;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface TentativeConnexionRepository extends Repository<TentativeConnexion, String> {

    TentativeConnexion saveAndFlush(TentativeConnexion tentative);

    List<TentativeConnexion> findByCleIn(Collection<String> cles);

    /**
     * Ajoute un échec en une seule instruction SQL, donc sans perte en cas d'échecs simultanés
     * sur plusieurs instances. Une fenêtre expirée repart de un. Renvoie 0 si la clé n'existe pas.
     */
    @Transactional
    @Modifying
    @Query("""
            update TentativeConnexion t
            set t.echecs = case when t.debutFenetre < :limite then 1 else t.echecs + 1 end,
                t.debutFenetre = case when t.debutFenetre < :limite then :maintenant else t.debutFenetre end
            where t.cle = :cle""")
    int ajouterEchec(@Param("cle") String cle, @Param("maintenant") Instant maintenant, @Param("limite") Instant limite);

    @Transactional
    @Modifying
    @Query("delete from TentativeConnexion t where t.cle in :cles")
    int oublier(@Param("cles") Collection<String> cles);

    @Transactional
    @Modifying
    @Query("delete from TentativeConnexion t where t.debutFenetre < :limite")
    int purgerAvant(@Param("limite") Instant limite);
}
