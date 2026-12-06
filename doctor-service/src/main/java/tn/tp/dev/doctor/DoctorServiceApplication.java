package tn.tp.dev.doctor;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import tn.tp.dev.doctor.doctor.Doctor;
import tn.tp.dev.doctor.doctor.DoctorRepository;
import tn.tp.dev.doctor.doctor.DoctorService;
import tn.tp.dev.doctor.slot.Slot;
import tn.tp.dev.doctor.slot.SlotRepository;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@SpringBootApplication
public class DoctorServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DoctorServiceApplication.class, args);
    }

    @Bean
    CommandLineRunner initDatabase(DoctorRepository doctorRepository, SlotRepository slotRepository) {
        return args -> {
            // 1. Medecins de demonstration : crees UNE SEULE FOIS (si la table est vide)
            List<Doctor> demo = List.of(
                new Doctor(null, "Dr. Ahmed Ben Ali", "Cardiologie", "+216 71 100 001", "Avenue Habib Bourguiba, Tunis",
                        "Cardiologue, specialiste des maladies du coeur et de l'hypertension.", 15, new BigDecimal("80")),
                new Doctor(null, "Dr. Salma Trabelsi", "Dermatologie", "+216 71 100 002", "Rue de Marseille, Tunis",
                        "Dermatologue : acne, eczema et dermatologie esthetique.", 10, new BigDecimal("70")),
                new Doctor(null, "Dr. Yassine Gharbi", "Pédiatrie", "+216 71 100 003", "Avenue de la Liberté, Tunis",
                        "Pediatre, suivi des nourrissons et des enfants.", 8, new BigDecimal("60")),
                new Doctor(null, "Dr. Leila Mansour", "ORL", "+216 71 100 004", "Rue de Palestine, Tunis",
                        "Oto-rhino-laryngologiste : oreilles, nez et gorge.", 12, new BigDecimal("70")),
                new Doctor(null, "Dr. Karim Jlassi", "Ophtalmologie", "+216 71 100 005", "Avenue Mohamed V, Tunis",
                        "Ophtalmologue : troubles de la vue et chirurgie de la cataracte.", 18, new BigDecimal("90")),
                new Doctor(null, "Dr. Mehdi Bouzid", "Médecine générale", "+216 71 100 006", "Rue de Carthage, Tunis",
                        "Medecin generaliste, consultations et suivi de famille.", 6, new BigDecimal("40")));
            if (doctorRepository.count() == 0) {
                doctorRepository.saveAll(demo);
            }

            // 1b. Anciennes lignes : on remplace les NULL existants par des valeurs par defaut
            for (Doctor doctor : doctorRepository.findAll()) {
                DoctorService.withoutNulls(doctor);
                // Medecin de demonstration sans details (anciennes lignes) : on remplit sa fiche
                if (doctor.getPhone().isBlank() && doctor.getAddress().isBlank() && doctor.getBio().isBlank()) {
                    demo.stream().filter(d -> d.getName().equals(doctor.getName())).findFirst().ifPresent(d -> {
                        doctor.setPhone(d.getPhone());
                        doctor.setAddress(d.getAddress());
                        doctor.setBio(d.getBio());
                        doctor.setExperienceYears(d.getExperienceYears());
                        doctor.setConsultationFee(d.getConsultationFee());
                    });
                }
                doctorRepository.save(doctor);
            }
            for (Slot slot : slotRepository.findAll()) {
                if (slot.getPatientId() == null || slot.getPatientName() == null) {
                    if (slot.getPatientId() == null) slot.setPatientId(0L);
                    if (slot.getPatientName() == null) slot.setPatientName("");
                    slotRepository.save(slot);
                }
            }

            // 2. Les creneaux passent avec le temps : si un medecin n'a plus aucun creneau
            //    libre a venir, on lui en genere pour les 7 prochains jours.
            for (Doctor doctor : doctorRepository.findAll()) {
                boolean hasFutureSlots = !slotRepository
                        .findByDoctorIdAndBookedFalseAndDateTimeAfterOrderByDateTime(doctor.getId(), LocalDateTime.now())
                        .isEmpty();
                if (!hasFutureSlots) {
                    createSlotsForNextDays(doctor, slotRepository);
                }
            }
        };
    }

    private void createSlotsForNextDays(Doctor doctor, SlotRepository slotRepository) {
        int[] hours = {9, 10, 11, 14, 15, 16};
        for (int day = 1; day <= 7; day++) {
            LocalDate date = LocalDate.now().plusDays(day);
            if (date.getDayOfWeek() == DayOfWeek.SUNDAY) {
                continue; // pas de consultation le dimanche
            }
            for (int hour : hours) {
                LocalDateTime dateTime = date.atTime(hour, 0);
                if (!slotRepository.existsByDoctorIdAndDateTime(doctor.getId(), dateTime)) {
                    slotRepository.save(new Slot(null, doctor.getId(), dateTime, false, 0L, ""));
                }
            }
        }
    }
}
