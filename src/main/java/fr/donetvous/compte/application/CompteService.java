package fr.donetvous.compte.application;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.commun.http.Paginations;
import fr.donetvous.compte.domaine.Genre;
import fr.donetvous.compte.domaine.StatutCompte;
import fr.donetvous.compte.domaine.Utilisateur;
import fr.donetvous.compte.domaine.UtilisateurRepository;

@Service
public class CompteService {

    private static final Logger JOURNAL = LoggerFactory.getLogger(CompteService.class);
    private static final int LONGUEUR_MAXIMALE_MOT_DE_PASSE = 72;

    private final UtilisateurRepository utilisateurs;
    private final PasswordEncoder encodeur;
    private final SessionsUtilisateur sessions;
    private final Clock horloge;

    public CompteService(UtilisateurRepository utilisateurs, PasswordEncoder encodeur,
                         SessionsUtilisateur sessions, Clock horloge) {
        this.utilisateurs = utilisateurs;
        this.encodeur = encodeur;
        this.sessions = sessions;
        this.horloge = horloge;
    }

    /** Crée un compte membre ; 409 si l'email est déjà utilisé, même en cas d'inscriptions simultanées. */
    @Transactional
    public Utilisateur inscrire(Inscription inscription) {
        // BCrypt ne prend en compte que 72 octets et Spring Security refuse d'encoder au-delà.
        if (inscription.motDePasse().getBytes(StandardCharsets.UTF_8).length > LONGUEUR_MAXIMALE_MOT_DE_PASSE) {
            throw new Erreurs.Invalide("Mot de passe trop long : 72 octets au plus (un caractère accentué en compte deux).");
        }
        String email = Emails.normaliser(inscription.email());
        if (utilisateurs.existsByEmail(email)) {
            throw new Erreurs.Conflit("Un compte existe déjà avec cet email.");
        }
        Utilisateur membre = Utilisateur.membre(email, inscription.nomAffiche().trim(),
                encodeur.encode(inscription.motDePasse()), inscription.genre(), horloge.instant());
        try {
            return utilisateurs.saveAndFlush(membre);
        } catch (DataIntegrityViolationException inscriptionSimultanee) {
            throw new Erreurs.Conflit("Un compte existe déjà avec cet email.");
        }
    }

    @Transactional
    public Utilisateur changerGenre(Long id, Genre genre) {
        Utilisateur utilisateur = exiger(id);
        utilisateur.changerGenre(genre);
        return utilisateur;
    }

    /** Renvoie l'utilisateur, ou 404 s'il n'existe pas. */
    @Transactional(readOnly = true)
    public Utilisateur exiger(Long id) {
        return utilisateurs.findById(id).orElseThrow(() -> new Erreurs.Introuvable("Utilisateur introuvable."));
    }

    /** Profil public : seulement les membres actifs ; un compte suspendu ou administrateur n'en a pas. */
    @Transactional(readOnly = true)
    public Utilisateur profilPublic(Long id) {
        return utilisateurs.findById(id)
                .filter(u -> u.estMembre() && u.estActif())
                .orElseThrow(() -> new Erreurs.Introuvable("Profil introuvable."));
    }

    /** Liste des comptes, éventuellement filtrée par statut, les plus récents d'abord. */
    @Transactional(readOnly = true)
    public Page<Utilisateur> lister(StatutCompte statut, Pageable pageable) {
        return statut == null
                ? utilisateurs.findAllByOrderByDateInscriptionDesc(Paginations.sansTri(pageable))
                : utilisateurs.findByStatutOrderByDateInscriptionDesc(statut, Paginations.sansTri(pageable));
    }

    /** Suspend le compte et supprime ses sessions ouvertes : il est déconnecté partout. */
    @Transactional
    public Utilisateur suspendre(Long id) {
        Utilisateur utilisateur = exiger(id);
        utilisateur.suspendre();
        fermerSessionsApresValidation(utilisateur.getEmail());
        return utilisateur;
    }

    /**
     * Spring Session écrit dans sa propre transaction : les sessions ne sont supprimées qu'après
     * le commit, sinon un échec de la suspension déconnecterait l'utilisateur pour rien.
     */
    private void fermerSessionsApresValidation(String email) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            sessions.fermerToutes(email);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                sessions.fermerToutes(email);
            }
        });
    }

    @Transactional
    public Utilisateur reactiver(Long id) {
        Utilisateur utilisateur = exiger(id);
        utilisateur.reactiver();
        return utilisateur;
    }

    /** Crée le premier administrateur s'il n'existe pas encore (configuration au démarrage). */
    @Transactional
    public void creerAdministrateurSiAbsent(String email, String motDePasse) {
        String normalise = Emails.normaliser(email);
        Optional<Utilisateur> existant = utilisateurs.findByEmail(normalise);
        if (existant.isPresent() && existant.get().estMembre()) {
            JOURNAL.warn("L'email administrateur configuré appartient déjà à un membre : aucun administrateur créé.");
        }
        if (existant.isEmpty()) {
            utilisateurs.save(Utilisateur.administrateur(normalise, "Administration", encodeur.encode(motDePasse), horloge.instant()));
        }
    }

    public record Inscription(String email, String nomAffiche, String motDePasse, Genre genre) {
    }
}
