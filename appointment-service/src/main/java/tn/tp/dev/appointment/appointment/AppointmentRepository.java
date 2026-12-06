package tn.tp.dev.appointment.appointment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    List<Appointment> findByPatientName(String patientName);

    // Les rendez-vous d'un medecin, du plus recent au plus ancien
    List<Appointment> findByDoctorIdOrderByIdDesc(Long doctorId);

    // Les rendez-vous d'un patient, du plus recent au plus ancien
    List<Appointment> findByPatientUsernameOrderByIdDesc(String patientUsername);
}
