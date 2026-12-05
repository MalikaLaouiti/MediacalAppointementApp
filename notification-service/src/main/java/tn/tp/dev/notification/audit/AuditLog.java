package tn.tp.dev.notification.audit;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// Journal d'activite alimente par les messages KAFKA (table "audit_logs")
@Entity
@Table(name = "audit_logs")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String eventType;
    private Long appointmentId;
    private String patientName;
    private String doctorName;
    private String slotTime;
    private String receivedAt;
}
