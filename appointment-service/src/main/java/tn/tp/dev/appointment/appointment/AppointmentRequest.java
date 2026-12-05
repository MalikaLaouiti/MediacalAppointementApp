package tn.tp.dev.appointment.appointment;

public record AppointmentRequest(Long doctorId, Long slotId, String patientName) {
}
