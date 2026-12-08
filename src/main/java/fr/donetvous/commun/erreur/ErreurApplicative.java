package fr.donetvous.commun.erreur;

import org.springframework.http.HttpStatus;

/** Erreur prévue par l'application, traduite en code HTTP par les gestionnaires d'erreurs. */
public abstract class ErreurApplicative extends RuntimeException {

    protected ErreurApplicative(String message) {
        super(message);
    }

    /** Code HTTP renvoyé au client pour cette erreur. */
    public abstract HttpStatus statut();
}
