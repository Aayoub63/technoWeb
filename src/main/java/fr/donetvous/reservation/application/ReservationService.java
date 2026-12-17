package fr.donetvous.reservation.application;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import fr.donetvous.annonce.application.AnnonceService;
import fr.donetvous.annonce.application.ConsultationAnnonces;
import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.Disponibilite;
import fr.donetvous.commun.erreur.Erreurs;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.compte.domaine.Utilisateur;
import fr.donetvous.lot.application.ConsultationLots;
import fr.donetvous.lot.application.LotService;
import fr.donetvous.lot.domaine.Lot;
import fr.donetvous.lot.domaine.StatutLot;
import fr.donetvous.messagerie.application.ConversationService;

/**
 * Réservation d'une annonce ou d'un lot pour un bénéficiaire identifié. Ce module orchestre
 * annonce, lot et messagerie : le bénéficiaire doit avoir contacté le donneur à ce sujet.
 * La réservation est une ressource privée : seuls le donneur et le bénéficiaire la voient.
 */
@Service
@Transactional
public class ReservationService {

    private final AnnonceService annonces;
    private final ConsultationAnnonces consultationAnnonces;
    private final LotService lots;
    private final ConsultationLots consultationLots;
    private final ConversationService conversations;

    public ReservationService(AnnonceService annonces, ConsultationAnnonces consultationAnnonces, LotService lots,
                              ConsultationLots consultationLots, ConversationService conversations) {
        this.annonces = annonces;
        this.consultationAnnonces = consultationAnnonces;
        this.lots = lots;
        this.consultationLots = consultationLots;
        this.conversations = conversations;
    }

    /** Idempotent : réserver de nouveau pour la même personne ne change rien. */
    public Reservation reserverAnnonce(Acteur acteur, Long annonceId, Long beneficiaireId) {
        Annonce annonce = annonces.pourModification(acteur, annonceId);
        if (annonce.getDisponibilite() == Disponibilite.RESERVEE && annonce.estBeneficiaire(beneficiaireId)) {
            return Reservation.de(annonce);
        }
        if (!conversations.aContacteSurAnnonce(beneficiaireId, annonceId)) {
            throw new Erreurs.Conflit("Le bénéficiaire doit d'abord vous avoir contacté au sujet de cette annonce.");
        }
        return Reservation.de(annonces.reserver(acteur, annonceId, beneficiaireId));
    }

    /** Annule la réservation d'une annonce (donneur ou bénéficiaire). */
    public void annulerAnnonce(Acteur acteur, Long annonceId) {
        annonces.annulerReservation(acteur, annonceId);
    }

    /** Réservation d'une annonce, visible du donneur et du bénéficiaire seulement (404 sinon). */
    @Transactional(readOnly = true)
    public Reservation consulterAnnonce(Acteur acteur, Long annonceId) {
        Annonce annonce = consultationAnnonces.trouver(annonceId);
        boolean concerne = annonce.estAuteur(acteur.id()) || annonce.estBeneficiaire(acteur.id());
        if (!concerne || annonce.getDisponibilite() != Disponibilite.RESERVEE || annonce.estDansUnLot()) {
            throw new Erreurs.Introuvable("Réservation introuvable.");
        }
        return Reservation.de(annonce);
    }

    /** Réserve un lot ; le bénéficiaire doit avoir contacté le donneur à son sujet (409 sinon). */
    public Reservation reserverLot(Acteur acteur, Long lotId, Long beneficiaireId) {
        Lot lot = lots.verifierDonneur(acteur, lotId);
        if (lot.getStatut() == StatutLot.RESERVE && lot.estBeneficiaire(beneficiaireId)) {
            return Reservation.de(lot);
        }
        if (!conversations.aContacteSurLot(beneficiaireId, lotId)) {
            throw new Erreurs.Conflit("Le bénéficiaire doit d'abord vous avoir contacté au sujet de ce lot.");
        }
        return Reservation.de(lots.reserver(acteur, lotId, beneficiaireId));
    }

    /** Annule la réservation d'un lot (donneur ou bénéficiaire). */
    public void annulerLot(Acteur acteur, Long lotId) {
        lots.annulerReservation(acteur, lotId);
    }

    /** Réservation d'un lot, visible du donneur et du bénéficiaire seulement (404 sinon). */
    @Transactional(readOnly = true)
    public Reservation consulterLot(Acteur acteur, Long lotId) {
        Lot lot = consultationLots.trouver(lotId);
        boolean concerne = lot.estDonneur(acteur.id()) || lot.estBeneficiaire(acteur.id());
        if (!concerne || lot.getStatut() != StatutLot.RESERVE) {
            throw new Erreurs.Introuvable("Réservation introuvable.");
        }
        return Reservation.de(lot);
    }

    /** Réservations qui concernent l'acteur : celles dont il bénéficie et celles qu'il a accordées. */
    @Transactional(readOnly = true)
    public MesReservations mesReservations(Acteur acteur) {
        return new MesReservations(consultationAnnonces.reserveesPour(acteur), consultationLots.reservesPour(acteur),
                consultationAnnonces.reserveesParLAuteur(acteur), consultationLots.reservesParLeDonneur(acteur));
    }

    public record MesReservations(List<Annonce> annoncesRecues, List<Lot> lotsRecus,
                                  List<Annonce> annoncesAccordees, List<Lot> lotsAccordes) {
    }

    public record Reservation(String sujet, Long sujetId, String titre, Long beneficiaireId, String beneficiaireNom,
                              Instant dateReservation) {

        static Reservation de(Annonce annonce) {
            Utilisateur beneficiaire = annonce.getBeneficiaire();
            return new Reservation("annonce", annonce.getId(), annonce.getTitre(), beneficiaire.getId(),
                    beneficiaire.getNomAffiche(), annonce.getDateReservation());
        }

        static Reservation de(Lot lot) {
            Utilisateur beneficiaire = lot.getBeneficiaire();
            return new Reservation("lot", lot.getId(), lot.getTitre(), beneficiaire.getId(),
                    beneficiaire.getNomAffiche(), lot.getDateReservation());
        }
    }
}
