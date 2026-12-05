package tn.tp.dev.aiassistant.triage;

import java.util.Collection;

/** Comparaison de noms de specialites, insensible aux accents et a la casse ("Pediatrie" = "Pédiatrie"). */
public final class SpecialtyMatcher {

    private SpecialtyMatcher() {
    }

    /** Medecine generale est toujours acceptee, meme si aucun medecin n'a cette specialite. */
    public static String resolve(String name, Collection<String> allowed) {
        if (name == null || name.isBlank()) {
            return null;
        }
        for (String candidate : allowed) {
            if (same(name, candidate)) {
                return candidate;
            }
        }
        return same(name, TriageEngine.GENERAL) ? TriageEngine.GENERAL : null;
    }

    public static boolean same(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        String na = TriageEngine.normalize(a);
        String nb = TriageEngine.normalize(b);
        if (na.isEmpty() || nb.isEmpty()) {
            return false;
        }
        if (na.equals(nb)) {
            return true;
        }
        // inclusion tolerée seulement pour des noms assez longs (evite "orl" dans un autre mot)
        return (nb.length() >= 5 && na.contains(nb)) || (na.length() >= 5 && nb.contains(na));
    }
}
