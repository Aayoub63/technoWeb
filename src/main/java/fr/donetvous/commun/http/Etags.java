package fr.donetvous.commun.http;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpOutputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.stereotype.Component;
import org.springframework.util.DigestUtils;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;

import fr.donetvous.commun.erreur.Erreurs;

/**
 * ETag fort des ressources API modifiables : empreinte de la représentation HAL produite
 * par le même convertisseur que celui qui écrit la réponse. Le même calcul sert au GET
 * (validation, 304) et aux modifications (If-Match, 412), d'où leur cohérence.
 * Les autres réponses GET (pages HTML anonymes, collections) reçoivent leur ETag du
 * ShallowEtagHeaderFilter, qui n'écrase pas un ETag déjà posé ici.
 */
@Component
public class Etags {

    private final ObjectProvider<RequestMappingHandlerAdapter> adaptateur;

    public Etags(ObjectProvider<RequestMappingHandlerAdapter> adaptateur) {
        this.adaptateur = adaptateur;
    }

    /** ETag fort d'une représentation HAL : empreinte des octets que le convertisseur écrira. */
    public String de(Object representation) {
        for (HttpMessageConverter<?> convertisseur : adaptateur.getObject().getMessageConverters()) {
            if (convertisseur.canWrite(representation.getClass(), MediaTypes.HAL_JSON)) {
                return empreinte(ecrire(convertisseur, representation));
            }
        }
        throw new IllegalStateException("Aucun convertisseur HAL pour " + representation.getClass());
    }

    /** Même format que ShallowEtagHeaderFilter : "0" suivi du MD5 hexadécimal du corps. */
    static String empreinte(byte[] corps) {
        return "\"0" + DigestUtils.md5DigestAsHex(corps) + "\"";
    }

    /**
     * Précondition d'une modification via l'API : If-Match est obligatoire (428) et doit
     * désigner la représentation actuelle, par comparaison forte (RFC 9110 §13.1.1), sinon 412.
     */
    public void exigerIfMatch(WebRequest requete, String etagActuel) {
        String ifMatch = requete.getHeader(HttpHeaders.IF_MATCH);
        if (ifMatch == null || ifMatch.isBlank()) {
            throw new Erreurs.PreconditionRequise();
        }
        if ("*".equals(ifMatch.trim())) {
            return;
        }
        boolean correspond = Arrays.stream(ifMatch.split(","))
                .map(String::trim)
                .filter(etag -> !etag.startsWith("W/"))
                .anyMatch(etagActuel::equals);
        if (!correspond) {
            throw new Erreurs.PreconditionEchouee();
        }
    }

    @SuppressWarnings("unchecked")
    private static byte[] ecrire(HttpMessageConverter<?> convertisseur, Object representation) {
        TamponSortie sortie = new TamponSortie();
        try {
            ((HttpMessageConverter<Object>) convertisseur).write(representation, MediaTypes.HAL_JSON, sortie);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return sortie.corps.toByteArray();
    }

    private static final class TamponSortie implements HttpOutputMessage {
        private final HttpHeaders entetes = new HttpHeaders();
        private final ByteArrayOutputStream corps = new ByteArrayOutputStream();

        @Override
        public OutputStream getBody() {
            return corps;
        }

        @Override
        public HttpHeaders getHeaders() {
            return entetes;
        }
    }
}
