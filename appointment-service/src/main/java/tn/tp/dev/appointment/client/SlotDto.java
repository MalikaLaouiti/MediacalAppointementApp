package tn.tp.dev.appointment.client;

import java.time.LocalDateTime;

public record SlotDto(Long id, Long doctorId, LocalDateTime dateTime, boolean booked, Long patientId, String patientName) {
}
