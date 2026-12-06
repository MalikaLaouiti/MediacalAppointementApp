package tn.tp.dev.aiassistant.doctor;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

// Vue d'un medecin renvoye par doctor-service (GET /doctors)
@JsonIgnoreProperties(ignoreUnknown = true)
public record DoctorInfo(Long id, String name, String specialty, String phone, String address, String bio,
                         Integer experienceYears, BigDecimal consultationFee) {

    // Constructeur court (tests, usages sans fiche detaillee)
    public DoctorInfo(Long id, String name, String specialty) {
        this(id, name, specialty, null, null, null, null, null);
    }
}
