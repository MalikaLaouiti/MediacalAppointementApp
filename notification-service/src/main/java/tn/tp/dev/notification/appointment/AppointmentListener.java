package tn.tp.dev.notification.appointment;

import tn.tp.dev.notification.config.RabbitConfig;
import tn.tp.dev.notification.notification.Notification;
import tn.tp.dev.notification.notification.NotificationService;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// Recoit les evenements de RabbitMQ et cree une notification (sauvegardee dans MySQL)
@Component
public class AppointmentListener {

    private final NotificationService notificationService;

    public AppointmentListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE)
    public void receiveAppointment(AppointmentEvent event) {
        String when = formatDate(event.slotTime());
        String message;
        if ("CANCELLED".equals(event.status())) {
            message = "Rendez-vous annulé : " + event.patientName() + " avec "
                    + event.doctorName() + " le " + when;
        } else {
            message = "Rendez-vous confirmé : " + event.patientName() + " avec "
                    + event.doctorName() + " le " + when;
        }
        System.out.println("Nouvel evenement recu (RabbitMQ) : " + event);
        System.out.println("Notification : " + message);

        Notification notification = new Notification(null, event.status(), message, event.patientName(),
                event.patientUsername(), event.doctorName(), event.slotTime(), LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS).toString());
        notificationService.add(notification);
    }

    // "2026-12-07T09:00" -> "07/12/2026 à 09:00" (si le format est inattendu, on garde le texte tel quel)
    private String formatDate(String isoDate) {
        try {
            return LocalDateTime.parse(isoDate).format(DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm"));
        } catch (Exception e) {
            return isoDate;
        }
    }
}
