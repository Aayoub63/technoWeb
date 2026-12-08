package fr.donetvous.commun.erreur;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

import fr.donetvous.commun.web.PageHtml;

/**
 * Erreurs des pages HTML : une page lisible, sans détail technique.
 * Ne s'applique qu'aux contrôleurs marqués {@link PageHtml}.
 */
@ControllerAdvice(annotations = PageHtml.class)
@Order(Ordered.LOWEST_PRECEDENCE)
public class ErreursPages {

    @ExceptionHandler(ErreurApplicative.class)
    ModelAndView erreurApplicative(ErreurApplicative erreur) {
        return page(erreur.statut(), erreur.getMessage());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ModelAndView modificationConcurrente() {
        return page(HttpStatus.CONFLICT, "Cette ressource a été modifiée entre-temps. Rechargez la page puis recommencez.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ModelAndView contrainteViolee() {
        return page(HttpStatus.CONFLICT, "L'opération entre en conflit avec des données existantes.");
    }

    @ExceptionHandler(PropertyReferenceException.class)
    ModelAndView triInconnu() {
        return page(HttpStatus.BAD_REQUEST, "Critère de tri inconnu.");
    }

    private static ModelAndView page(HttpStatus statut, String message) {
        ModelAndView vue = new ModelAndView("erreur");
        vue.setStatus(statut);
        vue.addObject("statut", statut.value());
        vue.addObject("message", message);
        return vue;
    }
}
