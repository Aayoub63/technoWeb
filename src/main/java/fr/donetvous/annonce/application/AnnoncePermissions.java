package fr.donetvous.annonce.application;

import org.springframework.stereotype.Component;

import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.annonce.domaine.Disponibilite;
import fr.donetvous.commun.securite.Acteur;

/**
 * Droits d'un acteur sur une annonce, du point de vue de l'interface : quels liens HAL et quels
 * boutons proposer. Les services appliquent les mêmes règles (contrôle de l'auteur, puis
 * méthodes métier de l'entité) ; les tests vérifient que les deux restent alignés.
 */
@Component
public class AnnoncePermissions {

    /**
     * L'auteur et l'administration voient toujours l'annonce ; les autres seulement si elle est
     * visible, non retirée et que son auteur est actif.
     */
    public boolean peutConsulter(Acteur acteur, Annonce annonce) {
        if (estAuteur(acteur, annonce) || acteur.estAdmin()) {
            return true;
        }
        return annonce.estConsultablePubliquement();
    }

    /**
     * L'auteur modifie son annonce tant qu'elle n'est ni donnée, ni retirée, ni masquée.
     */
    public boolean peutModifier(Acteur acteur, Annonce annonce) {
        if (!estAuteur(acteur, annonce)) {
            return false;
        }
        return annonce.estEnCours() && annonce.estVisible();
    }

    /**
     * L'auteur retire son annonce si elle est en cours et n'appartient pas à un lot.
     */
    public boolean peutRetirer(Acteur acteur, Annonce annonce) {
        if (!estAuteur(acteur, annonce)) {
            return false;
        }
        return annonce.estEnCours() && !annonce.estDansUnLot();
    }

    /**
     * Mêmes conditions que pour retirer ; en plus, l'annonce ne doit pas être masquée.
     */
    public boolean peutMarquerDonnee(Acteur acteur, Annonce annonce) {
        return peutRetirer(acteur, annonce) && annonce.estVisible();
    }

    /**
     * L'auteur réserve une annonce disponible, visible et hors lot.
     */
    public boolean peutReserver(Acteur acteur, Annonce annonce) {
        if (!estAuteur(acteur, annonce)) {
            return false;
        }
        boolean disponible = annonce.getDisponibilite() == Disponibilite.DISPONIBLE;
        return disponible && annonce.estVisible() && !annonce.estDansUnLot();
    }

    /**
     * Le donneur ou le bénéficiaire annule une réservation individuelle (celle d'un lot se gère sur le lot).
     */
    public boolean peutAnnulerReservation(Acteur acteur, Annonce annonce) {
        boolean concerne = estAuteur(acteur, annonce) || annonce.estBeneficiaire(acteur.id());
        boolean reservee = annonce.getDisponibilite() == Disponibilite.RESERVEE;
        return concerne && reservee && !annonce.estDansUnLot();
    }

    /**
     * Un membre autre que l'auteur contacte le donneur d'une annonce en cours et visible.
     */
    public boolean peutContacter(Acteur acteur, Annonce annonce) {
        if (!acteur.estMembre() || estAuteur(acteur, annonce)) {
            return false;
        }
        return annonce.estEnCours() && annonce.estConsultablePubliquement();
    }

    /**
     * Un membre met en favori l'annonce d'un autre membre.
     */
    public boolean peutMettreEnFavori(Acteur acteur, Annonce annonce) {
        return acteur.estMembre() && !estAuteur(acteur, annonce);
    }

    /**
     * Seule l'administration modère.
     */
    public boolean peutModerer(Acteur acteur) {
        return acteur.estAdmin();
    }

    private static boolean estAuteur(Acteur acteur, Annonce annonce) {
        return annonce.estAuteur(acteur.id());
    }
}
