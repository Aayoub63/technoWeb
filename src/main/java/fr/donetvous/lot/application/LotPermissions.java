package fr.donetvous.lot.application;

import java.util.List;

import org.springframework.stereotype.Component;

import fr.donetvous.annonce.domaine.Annonce;
import fr.donetvous.commun.securite.Acteur;
import fr.donetvous.lot.domaine.Lot;
import fr.donetvous.lot.domaine.StatutLot;

/** Droits sur un lot, partagés par les services et les assembleurs. */
@Component
public class LotPermissions {

    /** Un lot dissous ou contenant une annonce masquée n'est visible que du donneur et de l'administration. */
    public boolean peutConsulter(Acteur acteur, Lot lot, List<Annonce> annonces) {
        if (lot.estDonneur(acteur.id()) || acteur.estAdmin()) {
            return true;
        }
        boolean enCoursOuDonne = lot.getStatut() != StatutLot.DISSOUS;
        boolean toutesVisibles = annonces.stream().allMatch(Annonce::estVisible);
        return enCoursOuDonne && lot.donneurEstActif() && toutesVisibles;
    }

    /** Le donneur renomme un lot en cours. */
    public boolean peutRenommer(Acteur acteur, Lot lot) {
        return lot.estDonneur(acteur.id()) && lot.estEnCours();
    }

    /** Le donneur ajoute ou retire des annonces, ou dissout le lot, tant qu'il est disponible. */
    public boolean peutComposer(Acteur acteur, Lot lot) {
        return lot.estDonneur(acteur.id()) && lot.getStatut() == StatutLot.DISPONIBLE;
    }

    /** Le donneur marque comme donné un lot en cours. */
    public boolean peutDonner(Acteur acteur, Lot lot) {
        return lot.estDonneur(acteur.id()) && lot.estEnCours();
    }

    /** Le donneur réserve un lot disponible (mêmes conditions que pour le composer). */
    public boolean peutReserver(Acteur acteur, Lot lot) {
        return peutComposer(acteur, lot);
    }

    /** Le donneur ou le bénéficiaire annule la réservation d'un lot. */
    public boolean peutAnnulerReservation(Acteur acteur, Lot lot) {
        boolean concerne = lot.estDonneur(acteur.id()) || lot.estBeneficiaire(acteur.id());
        return concerne && lot.getStatut() == StatutLot.RESERVE;
    }

    /** Un membre autre que le donneur contacte le donneur d'un lot en cours et visible. */
    public boolean peutContacter(Acteur acteur, Lot lot, List<Annonce> annonces) {
        if (!acteur.estMembre() || lot.estDonneur(acteur.id())) {
            return false;
        }
        return lot.estEnCours() && peutConsulter(acteur, lot, annonces);
    }
}
