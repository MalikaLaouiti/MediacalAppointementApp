package tn.tp.dev.doctor.doctor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.tp.dev.doctor.slot.SlotRepository;

import java.util.List;

@Service
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final SlotRepository slotRepository;

    public DoctorService(DoctorRepository doctorRepository, SlotRepository slotRepository) {
        this.doctorRepository = doctorRepository;
        this.slotRepository = slotRepository;
    }

    public List<Doctor> findAll() {
        return doctorRepository.findAll();
    }

    public Doctor getById(Long id) {
        return doctorRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Doctor not found"));
    }

    public Doctor add(Doctor doctor) {
        validate(doctor);
        doctor.setId(null);
        return doctorRepository.save(withoutNulls(doctor));
    }

    public Doctor update(Long id, Doctor doctor) {
        getById(id);
        validate(doctor);
        doctor.setId(id);
        return doctorRepository.save(withoutNulls(doctor));
    }

    private void validate(Doctor doctor) {
        if (doctor.getName() == null || doctor.getName().isBlank()
                || doctor.getSpecialty() == null || doctor.getSpecialty().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nom et specialite obligatoires");
        }
        if ((doctor.getExperienceYears() != null && doctor.getExperienceYears() < 0)
                || (doctor.getConsultationFee() != null && doctor.getConsultationFee().signum() < 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Experience et tarif doivent etre positifs");
        }
    }

    // Remplace les valeurs absentes par des valeurs par defaut : pas de NULL en base
    public static Doctor withoutNulls(Doctor d) {
        if (d.getPhone() == null) d.setPhone("");
        if (d.getAddress() == null) d.setAddress("");
        if (d.getBio() == null) d.setBio("");
        if (d.getExperienceYears() == null) d.setExperienceYears(0);
        if (d.getConsultationFee() == null) d.setConsultationFee(java.math.BigDecimal.ZERO);
        return d;
    }

    @Transactional
    public void delete(Long id) {
        getById(id);
        slotRepository.deleteByDoctorId(id);
        doctorRepository.deleteById(id);
    }
}
