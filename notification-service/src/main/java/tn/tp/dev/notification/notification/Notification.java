package tn.tp.dev.notification.notification;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// Table "notifications" dans MySQL
@Entity
@Table(name = "notifications")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String type;            // CONFIRMED ou CANCELLED
    @Column(length = 500)
    private String message;
    private String patientName;
    private String patientUsername;
    private String doctorName;
    private String slotTime;
    private String createdAt;
}
