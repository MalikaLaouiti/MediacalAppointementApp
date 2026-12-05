package tn.tp.dev.aiassistant.triage;

// Resultat de l'analyse des symptomes (par l'IA ou par le moteur local)
public record TriageResult(String specialty, String urgency, String reply, boolean emergency, String source) {

    public static final String ROUTINE = "ROUTINE";
    public static final String URGENT = "URGENT";
    public static final String EMERGENCY = "EMERGENCY";
}
