package fr.donetvous.compte.application;

import java.util.Locale;

/** L'email sert d'identifiant de connexion : il est comparé et stocké en minuscules. */
public final class Emails {

    private Emails() {
    }

    /** Email sans espaces autour, en minuscules. */
    public static String normaliser(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
