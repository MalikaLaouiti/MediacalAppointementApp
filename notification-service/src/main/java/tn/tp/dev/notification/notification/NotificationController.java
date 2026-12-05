package tn.tp.dev.notification.notification;

import tn.tp.dev.notification.audit.AuditLog;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/notifications")
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    // Un patient voit SES notifications, l'admin voit tout.
    // (username et role sont mis dans l'exchange par JwtWebFilter)
    @GetMapping
    public Flux<Notification> getAllNotifications(ServerWebExchange exchange) {
        String username = exchange.getAttribute("username");
        return service.findFor(username, isAdmin(exchange));
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<Notification> streamNotifications(ServerWebExchange exchange) {
        String username = exchange.getAttribute("username");
        boolean admin = isAdmin(exchange);
        return service.stream().filter(n -> admin || n.getPatientUsername() != null
                && n.getPatientUsername().equals(username));
    }

    // Journal d'activite (alimente par Kafka) : ADMIN seulement
    @GetMapping("/audit")
    public Flux<AuditLog> audit(ServerWebExchange exchange) {
        if (!isAdmin(exchange)) {
            return Flux.error(new ResponseStatusException(HttpStatus.FORBIDDEN, "Reserve a l'administrateur"));
        }
        return service.findAudit();
    }

    private boolean isAdmin(ServerWebExchange exchange) {
        String role = exchange.getAttribute("role");
        return "ADMIN".equals(role);
    }
}
