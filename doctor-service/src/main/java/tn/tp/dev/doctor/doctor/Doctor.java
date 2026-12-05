package tn.tp.dev.doctor.doctor;

import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "doctors")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Doctor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String specialty;
    private String phone;
    private String address;
    @Column(length = 1000)
    private String bio;
    private Integer experienceYears;      // wrappers : les anciennes lignes ont NULL dans ces colonnes
    private BigDecimal consultationFee;   // en dinars (TND)
}
