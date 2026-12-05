package tn.tp.dev.authservice.auth;

// Corps de POST /auth/login. "username" peut etre le nom d'utilisateur OU l'email.
public record LoginRequest(String username, String password) {
}
