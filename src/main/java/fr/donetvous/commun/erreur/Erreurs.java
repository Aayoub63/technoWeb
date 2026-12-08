package fr.donetvous.commun.erreur;

import org.springframework.http.HttpStatus;

/** Les erreurs métier de l'application, une par code HTTP. */
public final class Erreurs {

    private Erreurs() {
    }

    /** 404 : la ressource n'existe pas, ou elle est privée et appartient à quelqu'un d'autre. */
    public static final class Introuvable extends ErreurApplicative {
        public Introuvable(String message) {
            super(message);
        }

        @Override
        public HttpStatus statut() {
            return HttpStatus.NOT_FOUND;
        }
    }

    /** 403 : la ressource est publique mais l'acteur n'a pas le droit d'agir dessus. */
    public static final class AccesRefuse extends ErreurApplicative {
        public AccesRefuse(String message) {
            super(message);
        }

        @Override
        public HttpStatus statut() {
            return HttpStatus.FORBIDDEN;
        }
    }

    /** 409 : l'opération viole une règle métier compte tenu de l'état actuel. */
    public static final class Conflit extends ErreurApplicative {
        public Conflit(String message) {
            super(message);
        }

        @Override
        public HttpStatus statut() {
            return HttpStatus.CONFLICT;
        }
    }

    /** 410 : l'annonce a été retirée par son auteur. */
    public static final class Retiree extends ErreurApplicative {
        public Retiree(String message) {
            super(message);
        }

        @Override
        public HttpStatus statut() {
            return HttpStatus.GONE;
        }
    }

    /** 422 : la demande est bien formée mais son contenu est invalide. */
    public static final class Invalide extends ErreurApplicative {
        public Invalide(String message) {
            super(message);
        }

        @Override
        public HttpStatus statut() {
            return HttpStatus.UNPROCESSABLE_CONTENT;
        }
    }

    /** 400 : la requête elle-même est incorrecte (paramètre ou tri non autorisé). */
    public static final class RequeteIncorrecte extends ErreurApplicative {
        public RequeteIncorrecte(String message) {
            super(message);
        }

        @Override
        public HttpStatus statut() {
            return HttpStatus.BAD_REQUEST;
        }
    }

    /** 412 : l'ETag fourni dans If-Match ne correspond plus à la représentation actuelle. */
    public static final class PreconditionEchouee extends ErreurApplicative {
        public PreconditionEchouee() {
            super("La ressource a été modifiée entre-temps : relisez-la avant de la modifier.");
        }

        @Override
        public HttpStatus statut() {
            return HttpStatus.PRECONDITION_FAILED;
        }
    }

    /** 428 : une modification via l'API doit fournir If-Match. */
    public static final class PreconditionRequise extends ErreurApplicative {
        public PreconditionRequise() {
            super("L'en-tête If-Match est obligatoire pour modifier cette ressource.");
        }

        @Override
        public HttpStatus statut() {
            return HttpStatus.PRECONDITION_REQUIRED;
        }
    }
}
