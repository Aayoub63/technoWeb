package fr.donetvous.commun.web;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marque les contrôleurs qui produisent des pages HTML. Les conseils propres aux pages
 * (erreurs HTML, données du bandeau) ne s'appliquent ainsi jamais aux contrôleurs de l'API.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface PageHtml {
}
