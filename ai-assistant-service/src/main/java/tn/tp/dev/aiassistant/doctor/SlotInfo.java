package tn.tp.dev.aiassistant.doctor;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

// Vue d'un creneau renvoye par doctor-service (GET /doctors/{id}/slots)
@JsonIgnoreProperties(ignoreUnknown = true)
public record SlotInfo(Long id, Long doctorId, String dateTime, boolean booked) {
}
