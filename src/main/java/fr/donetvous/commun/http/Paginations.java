package fr.donetvous.commun.http;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/** Aide pour les listes dont l'ordre est fixé par la requête. */
public final class Paginations {

    private Paginations() {
    }

    /** Garde la page et la taille demandées, mais ignore le tri envoyé par le client. */
    public static Pageable sansTri(Pageable pageable) {
        return pageable.isPaged() ? PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()) : pageable;
    }
}
