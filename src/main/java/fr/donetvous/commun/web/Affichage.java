package fr.donetvous.commun.web;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Aides d'affichage utilisées par les gabarits Thymeleaf ({@code @affichage.date(...)}). */
@Component("affichage")
public class Affichage {

    private static final ZoneId FUSEAU = ZoneId.of("Europe/Paris");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH).withZone(FUSEAU);
    private static final DateTimeFormatter DATE_HEURE = DateTimeFormatter.ofPattern("d MMM yyyy 'à' HH:mm", Locale.FRENCH).withZone(FUSEAU);

    /** Date au format français, par exemple « 3 nov. 2026 ». */
    public String date(Instant instant) {
        return instant == null ? "" : DATE.format(instant);
    }

    /** Date et heure au format français, fuseau Europe/Paris. */
    public String dateHeure(Instant instant) {
        return instant == null ? "" : DATE_HEURE.format(instant);
    }

    /** URL de la page courante avec un autre numéro de page, les filtres étant conservés. */
    public String page(int numero) {
        return ServletUriComponentsBuilder.fromCurrentRequest().replaceQueryParam("page", numero).build().toUriString();
    }
}
