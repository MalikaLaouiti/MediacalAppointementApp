package tn.tp.dev.aiassistant.triage;

// Un creneau propose au patient : il suffit de reprendre doctorId + slotId pour reserver
// via POST /appointment-service/appointments
public record Suggestion(Long doctorId, String doctorName, String specialty, Long slotId, String dateTime) {
}
