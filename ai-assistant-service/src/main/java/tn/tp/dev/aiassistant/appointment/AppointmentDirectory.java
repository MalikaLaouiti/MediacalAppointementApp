package tn.tp.dev.aiassistant.appointment;

import java.util.List;

// Acces aux rendez-vous du patient connecte (implemente par RestAppointmentDirectory)
public interface AppointmentDirectory {

    List<AppointmentInfo> myAppointments(String authHeader);
}
