package tn.tp.dev.aiassistant.doctor;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

// Vue d'un medecin renvoye par doctor-service (GET /doctors)
@JsonIgnoreProperties(ignoreUnknown = true)
public record DoctorInfo(Long id, String name, String specialty) {
}
