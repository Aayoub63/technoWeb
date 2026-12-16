package fr.donetvous.favori.application;

import java.time.Clock;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.donetvous.annonce.application.ConsultationAnnonces;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.commun.http.Paginations;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.compte.application.CompteService;
import fr.donetvous.favori.domaine.Favori;
import fr.donetvous.favori.domaine.FavoriRepository;

/** Les favoris s'ajoutent et se retirent de façon idempotente (PUT et DELETE). */
@Service
public class FavoriService {

    private final FavoriRepository favoris;
    private final ConsultationAnnonces annonces;
    private final CompteService comptes;
    private final Clock horloge;

    public FavoriService(FavoriRepository favoris, ConsultationAnnonces annonces, CompteService comptes, Clock horloge) {
        this.favoris = favoris;
        this.annonces = annonces;
        this.comptes = comptes;
        this.horloge = horloge;
    }

    /**
     * Renvoie vrai si le favori vient d'être créé, faux s'il existait déjà. Volontairement sans
     * transaction englobante : l'insertion a sa propre transaction, si bien qu'un ajout simultané
     * rejeté par la contrainte d'unicité ne fait pas échouer la requête (opération idempotente).
     */
    public boolean ajouter(Acteur acteur, Long annonceId) {
        Annonce annonce = annonces.consulter(acteur, annonceId);
        if (annonce.estAuteur(acteur.id())) {
            throw new Erreurs.Conflit("Vous ne pouvez pas mettre votre propre annonce en favori.");
        }
        if (favoris.existsByUtilisateurIdAndAnnonceId(acteur.id(), annonceId)) {
            return false;
        }
        try {
            favoris.saveAndFlush(new Favori(comptes.exiger(acteur.id()), annonce, horloge.instant()));
            return true;
        } catch (DataIntegrityViolationException ajoutSimultane) {
            return false;
        }
    }

    /** Retire l'annonce des favoris ; sans effet si elle n'y était pas (idempotent). */
    @Transactional
    public void retirer(Acteur acteur, Long annonceId) {
        favoris.deleteByUtilisateurIdAndAnnonceId(acteur.id(), annonceId);
    }

    @Transactional(readOnly = true)
    public boolean estFavori(Acteur acteur, Long annonceId) {
        return favoris.existsByUtilisateurIdAndAnnonceId(acteur.id(), annonceId);
    }

    @Transactional(readOnly = true)
    public long nombre(Acteur acteur) {
        return favoris.countByUtilisateurId(acteur.id());
    }

    /** Favoris de l'acteur, les plus récents d'abord. */
    @Transactional(readOnly = true)
    public Page<Favori> lister(Acteur acteur, Pageable pageable) {
        return favoris.findByUtilisateurIdOrderByDateAjoutDesc(acteur.id(), Paginations.sansTri(pageable));
    }
}
