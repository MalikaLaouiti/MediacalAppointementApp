package tn.tp.dev.appointment.client;

// Identique a Doctor de doctor-service (utilise aussi par le test de contrat)
public record DoctorDto(Long id, String name, String specialty) {
}
