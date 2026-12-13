package fr.donetvous.annonce.domaine;

import java.text.Normalizer;
import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

import fr.donetvous.commun.erreur.Erreurs;

/**
 * Normalisation des mots-clés : minuscules, sans accents, espaces réduits.
 * « Vélo » et « velo » désignent donc le même mot-clé.
 */
public final class MotsCles {

    public static final int MAXIMUM = 10;
    public static final int LONGUEUR_MAXIMALE = 30;

    private MotsCles() {
    }

    /** Normalise une liste de mots-clés (une entrée peut en contenir plusieurs, séparés par des virgules). */
    public static Set<String> normaliser(Collection<String> bruts) {
        Set<String> resultat = new TreeSet<>();
        if (bruts == null) {
            return resultat;
        }
        for (String brut : bruts) {
            if (brut == null) {
                continue;
            }
            for (String morceau : brut.split(",")) {
                String mot = normaliser(morceau);
                if (!mot.isEmpty()) {
                    if (mot.length() > LONGUEUR_MAXIMALE) {
                        throw new Erreurs.Invalide("Un mot-clé ne peut pas dépasser " + LONGUEUR_MAXIMALE + " caractères.");
                    }
                    resultat.add(mot);
                }
            }
        }
        if (resultat.size() > MAXIMUM) {
            throw new Erreurs.Invalide("Une annonce compte au plus " + MAXIMUM + " mots-clés.");
        }
        return resultat;
    }

    /** Normalise un mot-clé : sans accents, en minuscules, espaces réduits. */
    public static String normaliser(String mot) {
        String sansAccents = Normalizer.normalize(mot, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sansAccents.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }
}
