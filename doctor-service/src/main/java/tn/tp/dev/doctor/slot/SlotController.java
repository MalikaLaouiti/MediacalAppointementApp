package tn.tp.dev.doctor.slot;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/doctors/{doctorId}/slots")
public class SlotController {

    private final SlotService slotService;

    public SlotController(SlotService slotService) {
        this.slotService = slotService;
    }

    // GET /doctors/1/slots                     -> tous les creneaux
    // GET /doctors/1/slots?availableOnly=true  -> seulement les creneaux libres et a venir
    @GetMapping
    public List<Slot> getSlots(@PathVariable Long doctorId,
                               @RequestParam(defaultValue = "false") boolean availableOnly) {
        return slotService.getSlots(doctorId, availableOnly);
    }

    // ADMIN uniquement
    @PostMapping
    public Slot addSlot(@PathVariable Long doctorId, @RequestBody Slot slot) {
        return slotService.add(doctorId, slot);
    }

    // ADMIN uniquement (impossible si deja reserve)
    @DeleteMapping("/{slotId}")
    public void deleteSlot(@PathVariable Long doctorId, @PathVariable Long slotId) {
        slotService.delete(doctorId, slotId);
    }

    // Appele par appointment-service pour reserver un creneau
    @PutMapping("/{slotId}/book")
    public Slot bookSlot(@PathVariable Long doctorId, @PathVariable Long slotId,
                         @RequestBody(required = false) BookRequest request) {
        return slotService.book(doctorId, slotId, request);
    }

    // Appele par appointment-service quand un rendez-vous est annule
    @PutMapping("/{slotId}/release")
    public Slot releaseSlot(@PathVariable Long doctorId, @PathVariable Long slotId) {
        return slotService.release(doctorId, slotId);
    }
}
