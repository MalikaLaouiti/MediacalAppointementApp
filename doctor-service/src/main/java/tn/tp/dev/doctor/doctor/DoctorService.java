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
        if (doctor.getName() == null || doctor.getName().isBlank()
                || doctor.getSpecialty() == null || doctor.getSpecialty().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nom et specialite obligatoires");
        }
        if ((doctor.getExperienceYears() != null && doctor.getExperienceYears() < 0)
                || (doctor.getConsultationFee() != null && doctor.getConsultationFee().signum() < 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Experience et tarif doivent etre positifs");
        }
        doctor.setId(null);
        return doctorRepository.save(doctor);
    }

    @Transactional
    public void delete(Long id) {
        getById(id);
        slotRepository.deleteByDoctorId(id);
        doctorRepository.deleteById(id);
    }
}
