package tn.tp.dev.doctor.slot;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "slots")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Slot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long doctorId;
    private LocalDateTime dateTime;
    private boolean booked;
    private Long patientId = 0L;        // renseignes a la reservation ; 0 et "" = creneau libre
    private String patientName = "";
}
