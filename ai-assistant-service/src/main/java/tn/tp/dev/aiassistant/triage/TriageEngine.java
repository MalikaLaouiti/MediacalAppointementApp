package tn.tp.dev.aiassistant.triage;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Moteur de triage LOCAL (sans reseau, sans IA).
 * Il a deux roles :
 *  1. garde-fou de securite : detecter les urgences vitales AVANT tout appel a l'IA ;
 *  2. plan B : si l'API d'IA est indisponible, l'assistant continue de fonctionner.
 *
 * Les mots-cles sont compares sur un texte normalise (minuscules, sans accents, ponctuation -> espace).
 * Un mot-cle correspond au DEBUT d'un mot ; un espace final impose un mot entier ("avc ").
 */
public class TriageEngine {

    public static final String GENERAL = "Médecine générale";

    private static final Map<String, List<String>> SPECIALTY_KEYWORDS = new LinkedHashMap<>();

    private static final List<String> CHILD_KEYWORDS = List.of(
            "bebe", "enfant", "nourrisson", "mon fils", "ma fille", "mon petit", "ma petite", "pediatre",
            "baby", "my child", "my son", "my daughter", "toddler", "kid ");

    private static final List<String> EMERGENCY_KEYWORDS = List.of(
            "douleur thoracique", "douleur a la poitrine", "douleur dans la poitrine", "mal a la poitrine",
            "oppression thoracique", "crise cardiaque", "infarctus",
            "difficulte a respirer", "difficultes a respirer", "mal a respirer", "arrive pas a respirer",
            "arrive plus a respirer", "arrive plus a parler", "etouff", "ne respire plus",
            "perte de connaissance", "perdu connaissance", "evanoui", "inconscient",
            "hemorragie", "saignement abondant", "saigne beaucoup",
            "avc ", "paralysie", "visage qui tombe", "convulsion", "overdose", "empoisonn",
            "chest pain", "can t breathe", "cannot breathe", "difficulty breathing", "unconscious",
            "heavy bleeding", "stroke ", "seizure");

    private static final List<String> SELF_HARM_KEYWORDS = List.of(
            "suicid", "veux mourir", "envie de mourir", "envie d en finir", "me tuer", "want to die", "kill myself");

    private static final List<String> URGENT_KEYWORDS = List.of(
            "forte fievre", "fievre elevee", "fievre depuis", "douleur intense", "forte douleur", "insupportable",
            "sang ", "vomi", "high fever", "severe pain");

    static {
        SPECIALTY_KEYWORDS.put("Cardiologie", List.of(
                "coeur", "cardiaque", "poitrine", "thorax", "palpitation", "tension", "hypertension",
                "essouffl", "arythmie", "heart", "chest", "cholesterol"));
        SPECIALTY_KEYWORDS.put("Dermatologie", List.of(
                "peau", "bouton", "acne", "eczema", "demangeaison", "rougeur", "eruption", "psoriasis",
                "grain de beaute", "verrue", "urticaire", "mycose", "cheveux", "skin", "rash", "itch"));
        SPECIALTY_KEYWORDS.put("Pédiatrie", CHILD_KEYWORDS);
        SPECIALTY_KEYWORDS.put("ORL", List.of(
                "gorge", "oreille", "nez ", "sinus", "angine", "otite", "rhume", "amygdale", "enrouement",
                "throat", "ear ", "nose"));
        SPECIALTY_KEYWORDS.put("Ophtalmologie", List.of(
                "oeil", "yeux", "vision", "vue ", "paupiere", "conjonctivite", "lunettes", "eye"));
        SPECIALTY_KEYWORDS.put("Neurologie", List.of(
                "migraine", "vertige", "epilepsie", "tremblement", "engourdissement", "fourmillement", "memoire",
                "headache", "dizzy"));
        SPECIALTY_KEYWORDS.put("Gastro-entérologie", List.of(
                "ventre", "estomac", "nausee", "diarrhee", "constipation", "digestion", "reflux", "brulure d estomac",
                "vomi", "vomis", "gastr", "intestin", "ballonnement", "colique", "foie", "colon", "hemorroide",
                "indigestion", "stomach", "abdominal", "vomit", "nausea"));
        SPECIALTY_KEYWORDS.put("Pneumologie", List.of(
                "toux", "asthme", "bronch", "poumon", "respiration", "cough", "lung"));
        SPECIALTY_KEYWORDS.put("Orthopédie", List.of(
                "dos ", "genou", "epaule", "fracture", "entorse", "articulation", "cheville", "hanche", "tendon",
                "back pain", "knee", "shoulder"));
        SPECIALTY_KEYWORDS.put("Gynécologie", List.of(
                "grossesse", "enceinte", "regles", "menstru", "gynec", "pregnan", "contraception"));
        SPECIALTY_KEYWORDS.put("Psychiatrie", List.of(
                "anxiete", "depression", "angoisse", "insomnie", "stress", "deprime", "panique", "anxiety"));
    }

    /** Analyse un message de patient. Ne renvoie jamais null. */
    public TriageResult analyze(String message) {
        String text = pad(normalize(message));

        if (matchesAny(text, SELF_HARM_KEYWORDS)) {
            return new TriageResult(GENERAL, TriageResult.EMERGENCY,
                    "Je suis désolé que vous traversiez cela. Votre sécurité est la priorité : appelez le 190 (SAMU) "
                            + "dès maintenant ou rendez-vous aux urgences les plus proches, et ne restez pas seul(e) : "
                            + "parlez à un proche qui peut venir auprès de vous.",
                    true, "LOCAL_SAFETY");
        }
        if (matchesAny(text, EMERGENCY_KEYWORDS)) {
            return new TriageResult(GENERAL, TriageResult.EMERGENCY,
                    "Ces symptômes peuvent être graves. N'attendez pas un rendez-vous : appelez le 190 (SAMU) "
                            + "immédiatement ou rendez-vous aux urgences les plus proches.",
                    true, "LOCAL_SAFETY");
        }

        String specialty = detectSpecialty(text);
        String urgency = matchesAny(text, URGENT_KEYWORDS) ? TriageResult.URGENT : TriageResult.ROUTINE;

        StringBuilder reply = new StringBuilder();
        if (GENERAL.equals(specialty)) {
            reply.append("Je n'ai pas identifié de spécialité précise à partir de votre description ; "
                    + "une consultation en médecine générale est un bon point de départ.");
        } else {
            reply.append("D'après votre description, une consultation en ").append(specialty)
                    .append(" semble adaptée.");
        }
        if (TriageResult.URGENT.equals(urgency)) {
            reply.append(" Vos symptômes méritent une consultation rapide : choisissez le créneau le plus proche.");
        }
        reply.append(" Ceci n'est pas un diagnostic : seul un médecin peut en poser un.");
        return new TriageResult(specialty, urgency, reply.toString(), false, "LOCAL");
    }

    /** true si le message contient un signe d'urgence vitale (ou d'idees suicidaires). */
    public boolean isEmergency(String message) {
        String text = pad(normalize(message));
        return matchesAny(text, EMERGENCY_KEYWORDS) || matchesAny(text, SELF_HARM_KEYWORDS);
    }

    /** true si le message contient un signe d'urgence relative (fievre elevee, douleur intense...). */
    public boolean isUrgent(String message) {
        return matchesAny(pad(normalize(message)), URGENT_KEYWORDS);
    }

    /** Specialites connues du moteur (utilise quand l'annuaire des medecins est indisponible). */
    public List<String> knownSpecialties() {
        List<String> all = new ArrayList<>(SPECIALTY_KEYWORDS.keySet());
        all.add(GENERAL);
        return all;
    }

    /**
     * Specialites plausibles pour un message, de la plus probable a la moins probable
     * (uniquement celles qui ont au moins un mot-cle). Sert a proposer une alternative.
     */
    public List<String> rankSpecialties(String message) {
        String text = pad(normalize(message));
        if (matchesAny(text, CHILD_KEYWORDS)) {
            return List.of("Pédiatrie");
        }
        return SPECIALTY_KEYWORDS.entrySet().stream()
                .map(e -> Map.entry(e.getKey(), (int) e.getValue().stream().filter(k -> text.contains(" " + k)).count()))
                .filter(e -> e.getValue() > 0)
                .sorted((a, b) -> b.getValue() - a.getValue())
                .map(Map.Entry::getKey)
                .toList();
    }

    private String detectSpecialty(String text) {
        // Les mots lies a un enfant sont un signal fort : la pediatrie l'emporte
        if (matchesAny(text, CHILD_KEYWORDS)) {
            return "Pédiatrie";
        }
        String best = GENERAL;
        int bestScore = 0;
        for (Map.Entry<String, List<String>> entry : SPECIALTY_KEYWORDS.entrySet()) {
            int score = 0;
            for (String keyword : entry.getValue()) {
                if (text.contains(" " + keyword)) {
                    score++;
                }
            }
            if (score > bestScore) {
                bestScore = score;
                best = entry.getKey();
            }
        }
        return best;
    }

    private static boolean matchesAny(String paddedText, List<String> keywords) {
        for (String keyword : keywords) {
            if (paddedText.contains(" " + keyword)) {
                return true;
            }
        }
        return false;
    }

    private static String pad(String normalized) {
        return " " + normalized + " ";
    }

    /** minuscules, sans accents, tout ce qui n'est pas lettre/chiffre devient un espace. */
    public static String normalize(String input) {
        if (input == null) {
            return "";
        }
        String s = input.replace("œ", "oe").replace("Œ", "oe").replace("æ", "ae").replace("Æ", "ae");
        s = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        s = s.toLowerCase().replaceAll("[^a-z0-9]+", " ").trim();
        return s;
    }
}
