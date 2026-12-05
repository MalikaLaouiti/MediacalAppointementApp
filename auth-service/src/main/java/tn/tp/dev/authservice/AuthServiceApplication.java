package tn.tp.dev.authservice;

import tn.tp.dev.authservice.user.User;
import tn.tp.dev.authservice.user.UserRepository;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootApplication
public class AuthServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
    }

    // Au premier demarrage (table vide) on cree deux comptes de demonstration.
    // Aux demarrages suivants, rien n'est recree : les utilisateurs restent dans MySQL.
    @Bean
    CommandLineRunner initUsers(UserRepository userRepository, PasswordEncoder encoder) {
        return args -> {
            if (userRepository.count() == 0) {
                createUser(userRepository, encoder, "Administrateur", "admin", "admin@clinique.tn", "1234", "ADMIN");
                createUser(userRepository, encoder, "Patient Demo", "patient", "patient@clinique.tn", "1234", "PATIENT");
                System.out.println("Comptes de demonstration crees : admin/1234 et patient/1234");
            }
        };
    }

    private void createUser(UserRepository repo, PasswordEncoder encoder, String fullName,
                            String username, String email, String password, String role) {
        User user = new User();
        user.setFullName(fullName);
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword(encoder.encode(password));
        user.setRole(role);
        repo.save(user);
    }
}
