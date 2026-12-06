package tn.tp.dev.authservice.auth;

import tn.tp.dev.authservice.jwt.JwtService;
import tn.tp.dev.authservice.user.User;
import tn.tp.dev.authservice.user.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthController(JwtService jwtService, UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // POST /auth/login  { "username": "patient", "password": "1234" }
    // On peut aussi se connecter avec son email.
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        if (request.username() == null || request.password() == null) {
            return error(HttpStatus.BAD_REQUEST, "Identifiant et mot de passe obligatoires");
        }

        // 1. chercher l'utilisateur par username, sinon par email
        Optional<User> found = userRepository.findByUsername(request.username());
        if (found.isEmpty()) {
            found = userRepository.findByEmail(request.username());
        }

        // 2. verifier le mot de passe (compare avec le hash BCrypt de la base)
        if (found.isPresent() && passwordEncoder.matches(request.password(), found.get().getPassword())) {
            User user = found.get();
            String token = jwtService.generateToken(user.getId(), user.getUsername(), user.getRole(), user.getFullName(), user.getDoctorId());
            return ResponseEntity.ok(Map.of(
                    "token", token,
                    "username", user.getUsername(),
                    "fullName", user.getFullName(),
                    "role", user.getRole(),
                    "doctorId", user.getDoctorId()));
        }
        return error(HttpStatus.UNAUTHORIZED, "Identifiant ou mot de passe incorrect");
    }

    // POST /auth/register : cree un compte PATIENT
    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterRequest request) {
        if (isBlank(request.fullName()) || isBlank(request.username())
                || isBlank(request.email()) || isBlank(request.password())) {
            return error(HttpStatus.BAD_REQUEST, "Tous les champs sont obligatoires");
        }
        if (!request.email().contains("@")) {
            return error(HttpStatus.BAD_REQUEST, "Email invalide");
        }
        if (request.password().length() < 4) {
            return error(HttpStatus.BAD_REQUEST, "Le mot de passe doit contenir au moins 4 caracteres");
        }
        if (userRepository.existsByUsername(request.username())) {
            return error(HttpStatus.CONFLICT, "Ce nom d'utilisateur existe deja");
        }
        if (userRepository.existsByEmail(request.email())) {
            return error(HttpStatus.CONFLICT, "Cet email est deja utilise");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setUsername(request.username().trim());
        user.setEmail(request.email().trim());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole("PATIENT");   // un nouvel inscrit est toujours PATIENT
        userRepository.save(user);

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("message", "Compte cree, vous pouvez vous connecter"));
    }

    // POST /auth/doctors (ADMIN) : cree le compte de connexion d'un medecin existant
    @PostMapping("/doctors")
    public ResponseEntity<?> createDoctorAccount(@RequestBody DoctorAccountRequest request,
                                                 @RequestHeader(value = "Authorization", required = false) String authHeader) {
        // auth-service n'a pas de filtre JWT : on verifie ici que l'appelant est ADMIN
        if (!isAdmin(authHeader)) {
            return error(HttpStatus.FORBIDDEN, "Reserve a l'administrateur");
        }
        if (request.doctorId() == null || isBlank(request.fullName()) || isBlank(request.username())
                || isBlank(request.email()) || isBlank(request.password()) || request.password().length() < 4) {
            return error(HttpStatus.BAD_REQUEST, "Tous les champs sont obligatoires (mot de passe : 4 caracteres minimum)");
        }
        if (userRepository.existsByUsername(request.username()) || userRepository.existsByEmail(request.email())
                || userRepository.existsByDoctorId(request.doctorId())) {
            return error(HttpStatus.CONFLICT, "Ce compte (identifiant, email ou medecin) existe deja");
        }
        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setUsername(request.username().trim());
        user.setEmail(request.email().trim());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole("DOCTOR");
        user.setDoctorId(request.doctorId());
        userRepository.save(user);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("message", "Compte medecin cree"));
    }

    private boolean isAdmin(String authHeader) {
        try {
            return authHeader != null && authHeader.startsWith("Bearer ")
                    && "ADMIN".equals(jwtService.validateToken(authHeader.substring(7)).get("role", String.class));
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("message", message));
    }
}
