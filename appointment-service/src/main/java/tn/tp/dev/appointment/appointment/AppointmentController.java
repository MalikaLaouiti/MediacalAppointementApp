package tn.tp.dev.appointment.appointment;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/appointments")
public class AppointmentController {

    private final AppointmentService service;
    private final AppointmentRepository repository;

    public AppointmentController(AppointmentService service, AppointmentRepository repository) {
        this.service = service;
        this.repository = repository;
    }

    // Prendre un rendez-vous (le patient est identifie grace au JWT)
    @PostMapping
    public Appointment createAppointment(@RequestBody AppointmentRequest request,
                                         @RequestHeader("Authorization") String authHeader,
                                         Authentication auth) {
        return service.create(request, authHeader, auth.getName());
    }

    // ADMIN uniquement (voir SecurityConfig) : tous les rendez-vous
    @GetMapping
    public List<Appointment> getAllAppointments() {
        return repository.findAll(Sort.by(Sort.Direction.DESC, "id"));
    }

    // Popularite : nombre de rendez-vous confirmes par medecin (doctorId -> total), pour classer les medecins
    @GetMapping("/popularity")
    public Map<Long, Long> popularity() {
        Map<Long, Long> counts = new HashMap<>();
        repository.countConfirmedByDoctor().forEach(r -> counts.put((Long) r[0], (Long) r[1]));
        return counts;
    }

    // Mes rendez-vous
    @GetMapping("/me")
    public List<Appointment> getMyAppointments(Authentication auth) {
        return repository.findByPatientUsernameOrderByIdDesc(auth.getName());
    }

    // DOCTOR uniquement (voir SecurityConfig) : les rendez-vous pris chez moi
    @GetMapping("/doctor")
    public List<Appointment> getDoctorAppointments(Authentication auth) {
        return repository.findByDoctorIdOrderByIdDesc((Long) auth.getDetails());
    }

    @GetMapping("/{id}")
    public Appointment getAppointmentById(@PathVariable Long id, Authentication auth) {
        Appointment appointment = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found"));
        if (!isAdmin(auth) && !auth.getName().equals(appointment.getPatientUsername())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce rendez-vous ne vous appartient pas");
        }
        return appointment;
    }

    // Annuler un rendez-vous : PUT /appointments/5/cancel
    @PutMapping("/{id}/cancel")
    public Appointment cancel(@PathVariable Long id,
                              @RequestHeader("Authorization") String authHeader,
                              Authentication auth) {
        return service.cancel(id, authHeader, auth.getName(), isAdmin(auth));
    }

    private boolean isAdmin(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }
}
