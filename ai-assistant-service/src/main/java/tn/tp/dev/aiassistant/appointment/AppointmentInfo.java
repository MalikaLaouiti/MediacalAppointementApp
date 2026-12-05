package tn.tp.dev.aiassistant.appointment;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

// Un rendez-vous du patient, renvoye par appointment-service (GET /appointments/me)
@JsonIgnoreProperties(ignoreUnknown = true)
public record AppointmentInfo(Long id, String doctorName, String slotTime, String status) {
}
