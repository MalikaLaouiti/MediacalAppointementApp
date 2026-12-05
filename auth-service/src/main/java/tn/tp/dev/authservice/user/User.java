package tn.tp.dev.authservice.user;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

// Table "users" dans MySQL (base auth_db)
@Entity
@Table(name = "users")
@Data
@NoArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String username;

    @Column(unique = true)
    private String email;

    private String password;   // stocke chiffre avec BCrypt (jamais en clair)

    private String fullName;

    private String role;       // ADMIN ou PATIENT
}
