package tn.tp.dev.aiassistant.assistant;

import tn.tp.dev.aiassistant.appointment.AppointmentInfo;
import tn.tp.dev.aiassistant.triage.Suggestion;

import java.util.List;

// source : "AI:<fournisseur>" (reponse de l'IA), "LOCAL" (moteur de secours),
//          "LOCAL_SAFETY" (urgence detectee) ou "BOT" (reponse du chatbot a partir de la base de donnees)
// suggestions  : creneaux libres proposes (le patient clique pour reserver)
// appointments : rendez-vous du patient (quand il demande "mes rendez-vous")
public record ChatResponse(String reply, String specialty, String urgency, String source,
                           List<Suggestion> suggestions, List<AppointmentInfo> appointments, String disclaimer) {

    // Constructeur sans la liste des rendez-vous (utilise par le triage)
    public ChatResponse(String reply, String specialty, String urgency, String source,
                        List<Suggestion> suggestions, String disclaimer) {
        this(reply, specialty, urgency, source, suggestions, List.of(), disclaimer);
    }
}
