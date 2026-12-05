package tn.tp.dev.appointment.appointment;

import tn.tp.dev.appointment.client.DoctorClient;
import tn.tp.dev.appointment.client.DoctorDto;
import tn.tp.dev.appointment.client.SlotDto;
import tn.tp.dev.appointment.jwt.JwtService;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AppointmentService {

    private final AppointmentRepository repository;
    private final DoctorClient doctorClient;
    private final JwtService jwtService;
    private final AppointmentPublisher publisher;

    public AppointmentService(AppointmentRepository repository, DoctorClient doctorClient, JwtService jwtService,
                              AppointmentPublisher publisher) {
        this.repository = repository;
        this.doctorClient = doctorClient;
        this.jwtService = jwtService;
        this.publisher = publisher;
    }

    public Appointment create(AppointmentRequest request, String authHeader, String username) {
        if (request.doctorId() == null || request.slotId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "doctorId et slotId obligatoires");
        }
        // Si le nom du patient n'est pas fourni, on prend le nom d'utilisateur du JWT
        String patientName = (request.patientName() == null || request.patientName().isBlank())
                ? username : request.patientName();

        // 1. Verifier le medecin (appel REST a doctor-service)
        DoctorDto doctor = doctorClient.getDoctor(request.doctorId(), authHeader);
        // 2. Reserver le creneau (404 si inexistant, 409 si deja reserve)
        SlotDto slot = doctorClient.bookSlot(request.doctorId(), request.slotId(), userId(authHeader), patientName, authHeader);
        // 3. Enregistrer le rendez-vous dans MySQL
        Appointment appointment = repository.save(new Appointment(null, doctor.id(), doctor.name(),
                slot.id(), slot.dateTime().toString(), patientName, username, "CONFIRMED"));
        // 4. Publier l'evenement (communication asynchrone)
        publish(appointment);
        return appointment;
    }

    public Appointment cancel(Long id, String authHeader, String username, boolean isAdmin) {
        Appointment appointment = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found"));
        // Un patient ne peut annuler que ses propres rendez-vous
        if (!isAdmin && !username.equals(appointment.getPatientUsername())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce rendez-vous ne vous appartient pas");
        }
        if ("CANCELLED".equals(appointment.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Rendez-vous deja annule");
        }
        // Le creneau redevient libre chez le medecin
        doctorClient.releaseSlot(appointment.getDoctorId(), appointment.getSlotId(), authHeader);
        appointment.setStatus("CANCELLED");
        repository.save(appointment);
        publish(appointment);
        return appointment;
    }

    // id du compte patient, lu dans le JWT deja valide par le filtre
    private Long userId(String authHeader) {
        return jwtService.validateToken(authHeader.substring(7)).get("userId", Long.class);
    }

    private void publish(Appointment a) {
        publisher.publish(new AppointmentEvent(a.getId(), a.getPatientName(), a.getPatientUsername(),
                a.getDoctorId(), a.getDoctorName(), a.getSlotTime(), a.getStatus()));
    }
}
