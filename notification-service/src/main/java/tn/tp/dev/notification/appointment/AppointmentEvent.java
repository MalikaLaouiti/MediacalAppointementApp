package tn.tp.dev.notification.appointment;

// Meme structure que l'evenement publie par appointment-service (le JSON est identique)
public record AppointmentEvent(Long appointmentId, String patientName, String patientUsername, Long doctorId,
                               String doctorName, String slotTime, String status) {
}
