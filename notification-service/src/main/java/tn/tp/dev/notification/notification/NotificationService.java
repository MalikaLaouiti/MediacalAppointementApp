package tn.tp.dev.notification.notification;

import tn.tp.dev.notification.audit.AuditLog;
import tn.tp.dev.notification.audit.AuditLogRepository;

import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;
import reactor.core.scheduler.Schedulers;

@Service
public class NotificationService {

    private final NotificationRepository repository;
    private final AuditLogRepository auditRepository;
    private final Sinks.Many<Notification> sink = Sinks.many().multicast().directBestEffort();

    public NotificationService(NotificationRepository repository, AuditLogRepository auditRepository) {
        this.repository = repository;
        this.auditRepository = auditRepository;
    }

    // Appele par le listener RabbitMQ (thread classique) : sauvegarde en MySQL puis diffuse en temps reel
    public void add(Notification notification) {
        Notification saved = repository.save(notification);
        sink.tryEmitNext(saved);
    }

    // JDBC est bloquant : on l'execute sur un thread dedie pour ne pas bloquer WebFlux
    public Flux<Notification> findFor(String username, boolean admin) {
        return Flux.defer(() -> Flux.fromIterable(admin
                        ? repository.findAllByOrderByIdDesc()
                        : repository.findByPatientUsernameOrderByIdDesc(username)))
                .subscribeOn(Schedulers.boundedElastic());
    }

    public Flux<AuditLog> findAudit() {
        return Flux.defer(() -> Flux.fromIterable(auditRepository.findAllByOrderByIdDesc()))
                .subscribeOn(Schedulers.boundedElastic());
    }

    // Flux "temps reel" des nouvelles notifications
    public Flux<Notification> stream() {
        return sink.asFlux();
    }
}
