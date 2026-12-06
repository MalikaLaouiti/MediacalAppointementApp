package tn.tp.dev.doctor.slot;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.tp.dev.doctor.doctor.DoctorService;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class SlotService {

    private final SlotRepository slotRepository;
    private final DoctorService doctorService;

    public SlotService(SlotRepository slotRepository, DoctorService doctorService) {
        this.slotRepository = slotRepository;
        this.doctorService = doctorService;
    }

    public List<Slot> getSlots(Long doctorId, boolean availableOnly) {
        if (availableOnly) {
            return slotRepository.findByDoctorIdAndBookedFalseAndDateTimeAfterOrderByDateTime(doctorId, LocalDateTime.now());
        }
        return slotRepository.findByDoctorIdOrderByDateTime(doctorId);
    }

    public Slot add(Long doctorId, Slot slot) {
        doctorService.getById(doctorId);
        if (slot.getDateTime() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "dateTime obligatoire");
        }
        if (slotRepository.existsByDoctorIdAndDateTime(doctorId, slot.getDateTime())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Creneau deja existant");
        }
        slot.setId(null);
        slot.setDoctorId(doctorId);
        slot.setBooked(false);
        slot.setPatientId(0L);
        slot.setPatientName("");
        return slotRepository.save(slot);
    }

    public void delete(Long doctorId, Long slotId) {
        Slot slot = findSlotOfDoctor(doctorId, slotId);
        if (slot.isBooked()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Creneau deja reserve");
        }
        slotRepository.delete(slot);
    }

    public Slot book(Long doctorId, Long slotId, BookRequest request) {
        Slot slot = findSlotOfDoctor(doctorId, slotId);
        if (slot.isBooked()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Slot already booked");
        }
        slot.setBooked(true);
        if (request != null) {
            slot.setPatientId(request.patientId() != null ? request.patientId() : 0L);
            slot.setPatientName(request.patientName() != null ? request.patientName() : "");
        }
        return slotRepository.save(slot);
    }

    public Slot release(Long doctorId, Long slotId) {
        Slot slot = findSlotOfDoctor(doctorId, slotId);
        slot.setBooked(false);
        slot.setPatientId(0L);
        slot.setPatientName("");
        return slotRepository.save(slot);
    }

    private Slot findSlotOfDoctor(Long doctorId, Long slotId) {
        Slot slot = slotRepository.findById(slotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Slot not found"));
        if (!slot.getDoctorId().equals(doctorId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Slot does not belong to this doctor");
        }
        return slot;
    }
}
