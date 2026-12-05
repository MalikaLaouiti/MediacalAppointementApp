package tn.tp.dev.doctor.slot;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface SlotRepository extends JpaRepository<Slot, Long> {

    List<Slot> findByDoctorId(Long doctorId);

    List<Slot> findByDoctorIdAndBookedFalse(Long doctorId);

    // Tous les creneaux d'un medecin, du plus proche au plus lointain
    List<Slot> findByDoctorIdOrderByDateTime(Long doctorId);

    // Creneaux libres ET dans le futur, tries par date
    List<Slot> findByDoctorIdAndBookedFalseAndDateTimeAfterOrderByDateTime(Long doctorId, LocalDateTime now);

    boolean existsByDoctorIdAndDateTime(Long doctorId, LocalDateTime dateTime);

    void deleteByDoctorId(Long doctorId);
}
