package fr.donetvous.administration.application;

import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.donetvous.administration.domaine.ActionModeration;
import fr.donetvous.administration.domaine.ActionModeration.Cible;
import fr.donetvous.administration.domaine.ActionModeration.Type;
import fr.donetvous.administration.domaine.JournalModeration;
import fr.donetvous.annonce.application.AnnonceService;
import fr.donetvous.annonce.application.ConsultationAnnonces;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.Visibilite;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.commun.http.Paginations;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.compte.application.CompteService;
import fr.donetvous.compte.domaine.StatutCompte;
import fr.donetvous.compte.domaine.Utilisateur;

/**
 * Modération. Le rôle ADMIN est exigé ici, en plus de la règle d'URL sur /admin/**.
 * L'administrateur passe par les méthodes métier (masquer, suspendre) : il ne modifie jamais
 * le contenu d'une annonce et n'a pas accès aux conversations. Chaque action est journalisée,
 * avec un motif obligatoire.
 */
@Service
@Transactional
@PreAuthorize("hasRole('ADMIN')")
public class ModerationService {

    private static final Logger JOURNAL_APPLICATIF = LoggerFactory.getLogger(ModerationService.class);
    private static final int LONGUEUR_MAXIMALE_MOTIF = 500;

    private final AnnonceService annonces;
    private final ConsultationAnnonces consultationAnnonces;
    private final CompteService comptes;
    private final JournalModeration journal;
    private final Clock horloge;

    public ModerationService(AnnonceService annonces, ConsultationAnnonces consultationAnnonces, CompteService comptes,
                             JournalModeration journal, Clock horloge) {
        this.annonces = annonces;
        this.consultationAnnonces = consultationAnnonces;
        this.comptes = comptes;
        this.journal = journal;
        this.horloge = horloge;
    }

    /** Masque une annonce et l'inscrit au journal. Le motif est obligatoire (422 sinon). */
    public Annonce masquerAnnonce(Acteur admin, Long annonceId, String motif) {
        String motifValide = exigerMotif(motif);
        Annonce annonce = annonces.masquer(annonceId, motifValide);
        tracer(admin, Type.MASQUER, Cible.ANNONCE, annonceId, motifValide);
        return annonce;
    }

    /** Rend de nouveau visible une annonce masquée et l'inscrit au journal, avec un motif. */
    public Annonce reafficherAnnonce(Acteur admin, Long annonceId, String motif) {
        String motifValide = exigerMotif(motif);
        Annonce annonce = annonces.reafficher(annonceId);
        tracer(admin, Type.REAFFICHER, Cible.ANNONCE, annonceId, motifValide);
        return annonce;
    }

    /** Suspend un compte, ce qui ferme ses sessions. Interdit sur soi-même ou sur un autre administrateur (409). */
    public Utilisateur suspendre(Acteur admin, Long utilisateurId, String motif) {
        String motifValide = exigerMotif(motif);
        if (admin.est(utilisateurId)) {
            throw new Erreurs.Conflit("Vous ne pouvez pas suspendre votre propre compte.");
        }
        Utilisateur utilisateur = comptes.suspendre(utilisateurId);
        tracer(admin, Type.SUSPENDRE, Cible.UTILISATEUR, utilisateurId, motifValide);
        return utilisateur;
    }

    /** Réactive un compte suspendu et l'inscrit au journal, avec un motif. */
    public Utilisateur reactiver(Acteur admin, Long utilisateurId, String motif) {
        String motifValide = exigerMotif(motif);
        Utilisateur utilisateur = comptes.reactiver(utilisateurId);
        tracer(admin, Type.REACTIVER, Cible.UTILISATEUR, utilisateurId, motifValide);
        return utilisateur;
    }

    /** Liste des comptes, éventuellement filtrée par statut, les plus récents d'abord. */
    @Transactional(readOnly = true)
    public Page<Utilisateur> utilisateurs(StatutCompte statut, Pageable pageable) {
        return comptes.lister(statut, pageable);
    }

    /** Compte d'un utilisateur, pour la modération (404 s'il n'existe pas). */
    @Transactional(readOnly = true)
    public Utilisateur utilisateur(Long utilisateurId) {
        return comptes.exiger(utilisateurId);
    }

    /** Fiche de modération d'un compte : le compte, son nombre d'annonces et son historique de modération. */
    @Transactional(readOnly = true)
    public FicheUtilisateur fiche(Long utilisateurId, Pageable pageable) {
        Utilisateur utilisateur = comptes.exiger(utilisateurId);
        return new FicheUtilisateur(utilisateur, consultationAnnonces.nombreDAnnonces(utilisateurId),
                journal.findByCibleTypeAndCibleIdOrderByDateActionDesc(Cible.UTILISATEUR, utilisateurId, Paginations.sansTri(pageable)));
    }

    /** Toutes les annonces, masquées comprises, éventuellement filtrées par visibilité. */
    @Transactional(readOnly = true)
    public Page<Annonce> annonces(Visibilite visibilite, Pageable pageable) {
        return consultationAnnonces.pourModeration(visibilite, pageable);
    }

    /** Une annonce, quel que soit son statut, pour la modération. */
    @Transactional(readOnly = true)
    public Annonce annonce(Long annonceId) {
        return consultationAnnonces.trouver(annonceId);
    }

    /** Journal de modération, de l'action la plus récente à la plus ancienne. */
    @Transactional(readOnly = true)
    public Page<ActionModeration> journal(Pageable pageable) {
        return journal.findAllByOrderByDateActionDesc(Paginations.sansTri(pageable));
    }

    private void tracer(Acteur admin, Type type, Cible cible, Long cibleId, String motif) {
        journal.save(new ActionModeration(comptes.exiger(admin.id()), type, cible, cibleId, motif, horloge.instant()));
        JOURNAL_APPLICATIF.info("Modération : admin={} action={} cible={}#{}", admin.id(), type, cible, cibleId);
    }

    private static String exigerMotif(String motif) {
        if (motif == null || motif.isBlank()) {
            throw new Erreurs.Invalide("Le motif est obligatoire pour toute action de modération.");
        }
        if (motif.length() > LONGUEUR_MAXIMALE_MOTIF) {
            throw new Erreurs.Invalide("Le motif ne peut pas dépasser " + LONGUEUR_MAXIMALE_MOTIF + " caractères.");
        }
        return motif.trim();
    }

    public record FicheUtilisateur(Utilisateur utilisateur, long nombreAnnonces, Page<ActionModeration> historique) {
    }
}
