package fr.donetvous.commun.erreur;

import java.util.List;
import java.util.Map;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Erreurs des contrôleurs API, au format application/problem+json (RFC 9457).
 * Passe avant {@link ErreursPages} : un contrôleur REST est aussi un @Controller.
 */
@RestControllerAdvice(annotations = RestController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ErreursApi extends ResponseEntityExceptionHandler {

    @ExceptionHandler(ErreurApplicative.class)
    ProblemDetail erreurApplicative(ErreurApplicative erreur) {
        return ProblemDetail.forStatusAndDetail(erreur.statut(), erreur.getMessage());
    }

    /** Un conflit détecté par @Version au commit revient à une précondition échouée. */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail modificationConcurrente() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.PRECONDITION_FAILED,
                "La ressource a été modifiée entre-temps : relisez-la avant de la modifier.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail contrainteViolee() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "L'opération entre en conflit avec des données existantes.");
    }

    @ExceptionHandler(PropertyReferenceException.class)
    ProblemDetail triInconnu(PropertyReferenceException erreur) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Critère de tri inconnu : " + erreur.getPropertyName());
    }

    /** Une valeur impossible à convertir donne 400 ; un contenu invalide donne 422. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException erreur,
                                                                  HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        boolean conversionImpossible = erreur.getFieldErrors().stream().anyMatch(e -> e.isBindingFailure());
        HttpStatus statut = conversionImpossible ? HttpStatus.BAD_REQUEST : HttpStatus.UNPROCESSABLE_CONTENT;
        ProblemDetail probleme = ProblemDetail.forStatusAndDetail(statut, "Données invalides.");
        // Le message d'un échec de conversion cite les classes Java : on ne le renvoie pas au client.
        List<Map<String, String>> champs = erreur.getFieldErrors().stream()
                .map(e -> Map.of("champ", e.getField(),
                        "message", e.isBindingFailure() ? "Valeur non reconnue." : String.valueOf(e.getDefaultMessage())))
                .toList();
        probleme.setProperty("erreurs", champs);
        return ResponseEntity.status(statut).body(probleme);
    }
}
