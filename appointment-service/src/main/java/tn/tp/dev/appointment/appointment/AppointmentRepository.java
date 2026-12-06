package tn.tp.dev.appointment.appointment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    List<Appointment> findByPatientName(String patientName);

    // Nombre de rendez-vous confirmes par medecin : [doctorId, total]
    @Query("select a.doctorId, count(a) from Appointment a where a.status = 'CONFIRMED' group by a.doctorId")
    List<Object[]> countConfirmedByDoctor();

    // Les rendez-vous d'un medecin, du plus recent au plus ancien
    List<Appointment> findByDoctorIdOrderByIdDesc(Long doctorId);

    // Les rendez-vous d'un patient, du plus recent au plus ancien
    List<Appointment> findByPatientUsernameOrderByIdDesc(String patientUsername);
}
