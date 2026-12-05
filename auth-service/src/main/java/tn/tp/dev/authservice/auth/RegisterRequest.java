package tn.tp.dev.authservice.auth;

// Corps de POST /auth/register
public record RegisterRequest(String fullName, String username, String email, String password) {
}
