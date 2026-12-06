package tn.tp.dev.aiassistant.appointment;

import java.util.List;
import java.util.Map;

// Acces aux rendez-vous du patient connecte (implemente par RestAppointmentDirectory)
public interface AppointmentDirectory {

    List<AppointmentInfo> myAppointments(String authHeader);

    // Nombre de rendez-vous confirmes par medecin (doctorId -> total) ; vide par defaut
    default Map<Long, Long> doctorPopularity(String authHeader) {
        return Map.of();
    }
}
