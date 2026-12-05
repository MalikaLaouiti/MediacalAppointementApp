package tn.tp.dev.appointment.appointment;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "appointments")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long doctorId;
    private String doctorName;
    private Long slotId;
    private String slotTime;
    private String patientName;
    private String patientUsername;   // le compte qui a pris le rendez-vous (vient du JWT)
    private String status;            // CONFIRMED ou CANCELLED
}
