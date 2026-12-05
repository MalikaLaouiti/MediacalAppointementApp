package tn.tp.dev.notification.audit;

import tn.tp.dev.notification.appointment.AppointmentEvent;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

// Consommateur KAFKA : enregistre chaque evenement dans le journal d'activite (table audit_logs).
// Actif seulement si app.kafka.enabled=true
@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true")
public class KafkaAuditListener {

    private final ObjectMapper objectMapper;
    private final AuditLogRepository repository;

    public KafkaAuditListener(ObjectMapper objectMapper, AuditLogRepository repository) {
        this.objectMapper = objectMapper;
        this.repository = repository;
    }

    @KafkaListener(topics = "appointment-events", groupId = "notification-audit")
    public void onMessage(String json) {
        try {
            AppointmentEvent event = objectMapper.readValue(json, AppointmentEvent.class);
            repository.save(new AuditLog(null, event.status(), event.appointmentId(), event.patientName(),
                    event.doctorName(), event.slotTime(), LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS).toString()));
            System.out.println("Evenement recu (Kafka) : " + event);
        } catch (Exception e) {
            System.err.println("Message Kafka illisible : " + e.getMessage());
        }
    }
}
