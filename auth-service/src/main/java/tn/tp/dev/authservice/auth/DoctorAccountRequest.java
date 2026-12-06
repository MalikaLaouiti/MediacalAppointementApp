package tn.tp.dev.authservice.auth;

// Corps de POST /auth/doctors (ADMIN)
public record DoctorAccountRequest(Long doctorId, String fullName, String username, String email, String password) {
}
