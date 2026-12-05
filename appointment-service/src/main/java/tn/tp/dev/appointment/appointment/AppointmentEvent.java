package tn.tp.dev.appointment.appointment;

// Evenement publie (RabbitMQ + Kafka) quand un rendez-vous est cree ou annule.
// status = CONFIRMED ou CANCELLED
public record AppointmentEvent(Long appointmentId, String patientName, String patientUsername, Long doctorId,
                               String doctorName, String slotTime, String status) {
}
