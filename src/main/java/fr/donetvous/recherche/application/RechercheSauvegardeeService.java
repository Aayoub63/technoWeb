package fr.donetvous.recherche.application;

import java.time.Clock;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.donetvous.annonce.application.ConsultationAnnonces;
import fr.donetvous.annonce.domaine.CriteresRecherche;
import fr.donetvous.annonce.domaine.Departement;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.compte.application.CompteService;
import fr.donetvous.recherche.domaine.RechercheSauvegardee;
import fr.donetvous.recherche.domaine.RechercheSauvegardeeRepository;

/** Les recherches sauvegardées sont privées : une recherche d'autrui donne 404. */
@Service
@Transactional
public class RechercheSauvegardeeService {

    public static final int MAXIMUM_PAR_MEMBRE = 20;

    private final RechercheSauvegardeeRepository recherches;
    private final ConsultationAnnonces annonces;
    private final CompteService comptes;
    private final Clock horloge;

    public RechercheSauvegardeeService(RechercheSauvegardeeRepository recherches, ConsultationAnnonces annonces,
                                       CompteService comptes, Clock horloge) {
        this.recherches = recherches;
        this.annonces = annonces;
        this.comptes = comptes;
        this.horloge = horloge;
    }

    /** Sauvegarde une recherche : au moins un critère, un nom unique, 20 au plus par membre. */
    public RechercheSauvegardee creer(Acteur acteur, String nom, CriteresRecherche criteres, boolean alertes) {
        if (recherches.countByProprietaireId(acteur.id()) >= MAXIMUM_PAR_MEMBRE) {
            throw new Erreurs.Conflit("Vous avez atteint le maximum de " + MAXIMUM_PAR_MEMBRE + " recherches sauvegardées.");
        }
        exigerNomLibre(acteur, nom, 0L);
        return recherches.save(RechercheSauvegardee.creer(comptes.exiger(acteur.id()), nom, criteres,
                departement(criteres), alertes, horloge.instant()));
    }

    /** Remplace le nom, les critères et le choix des notifications. */
    public RechercheSauvegardee remplacer(Acteur acteur, Long id, String nom, CriteresRecherche criteres, boolean alertes) {
        RechercheSauvegardee recherche = exiger(acteur, id);
        exigerNomLibre(acteur, nom, id);
        recherche.redefinir(nom, criteres, departement(criteres), alertes);
        return recherche;
    }

    /** Active ou désactive les notifications de cette recherche. */
    public RechercheSauvegardee changerNotifications(Acteur acteur, Long id, boolean actives) {
        RechercheSauvegardee recherche = exiger(acteur, id);
        recherche.changerNotifications(actives);
        return recherche;
    }

    /** Supprime la recherche et ses notifications. */
    public void supprimer(Acteur acteur, Long id) {
        recherches.delete(exiger(acteur, id));
    }

    /** Recherche de l'acteur, ou 404. */
    @Transactional(readOnly = true)
    public RechercheSauvegardee consulter(Acteur acteur, Long id) {
        return exiger(acteur, id);
    }

    /** Recherches de l'acteur, les plus récentes d'abord. */
    @Transactional(readOnly = true)
    public List<RechercheSauvegardee> lister(Acteur acteur) {
        return recherches.findByProprietaireIdOrderByDateCreationDesc(acteur.id());
    }

    /** Un nom par recherche pour un même membre (doublé d'une contrainte d'unicité en base). */
    private void exigerNomLibre(Acteur acteur, String nom, Long idExclu) {
        if (nom != null && recherches.existsByProprietaireIdAndNomAndIdNot(acteur.id(), nom.trim(), idExclu)) {
            throw new Erreurs.Conflit("Vous avez déjà une recherche nommée « " + nom.trim() + " ».");
        }
    }

    private RechercheSauvegardee exiger(Acteur acteur, Long id) {
        return recherches.findByIdAndProprietaireId(id, acteur.id())
                .orElseThrow(() -> new Erreurs.Introuvable("Recherche introuvable."));
    }

    private Departement departement(CriteresRecherche criteres) {
        if (criteres.departementCode() == null) {
            return null;
        }
        return annonces.departement(criteres.departementCode())
                .orElseThrow(() -> new Erreurs.Invalide("Département inconnu : " + criteres.departementCode()));
    }
}
