package fr.donetvous.recherche.domaine;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import fr.donetvous.annonce.domaine.Categorie;
import fr.donetvous.annonce.domaine.Etat;
import fr.donetvous.annonce.domaine.ModeRemise;
import fr.donetvous.compte.domaine.StatutCompte;

public interface RechercheSauvegardeeRepository extends Repository<RechercheSauvegardee, Long> {

    RechercheSauvegardee save(RechercheSauvegardee recherche);

    void delete(RechercheSauvegardee recherche);

    Optional<RechercheSauvegardee> findByIdAndProprietaireId(Long id, Long proprietaireId);

    List<RechercheSauvegardee> findByProprietaireIdOrderByDateCreationDesc(Long proprietaireId);

    long countByProprietaireId(Long proprietaireId);

    boolean existsByProprietaireIdAndNomAndIdNot(Long proprietaireId, String nom, Long id);

    /**
     * Préfiltrage SQL des recherches qui peuvent correspondre à une nouvelle annonce : alertes
     * actives, propriétaire actif et différent de l'auteur, critères simples compatibles.
     * Le texte et les mots-clés sont ensuite vérifiés en mémoire sur ces seuls candidats.
     */
    @Query("""
            select r from RechercheSauvegardee r
            where r.notificationsActives = true
              and r.proprietaire.statut = :actif
              and r.proprietaire.id <> :auteurId
              and (r.departement is null or r.departement.code = :departement)
              and (r.categorie is null or r.categorie = :categorie)
              and (r.etat is null or r.etat = :etat)
              and (r.modeRemise is null or r.modeRemise = :modeRemise)""")
    List<RechercheSauvegardee> candidates(@Param("auteurId") Long auteurId, @Param("departement") String departement,
                                          @Param("categorie") Categorie categorie,
                                          @Param("etat") Etat etat, @Param("modeRemise") ModeRemise modeRemise,
                                          @Param("actif") StatutCompte actif);
}
