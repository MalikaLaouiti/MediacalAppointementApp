package tn.tp.dev.appointment.appointment;

import tn.tp.dev.appointment.config.AppConfig;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

// Publie l'evenement de maniere asynchrone :
//  - RabbitMQ : toujours (consomme par notification-service pour creer la notification)
//  - Kafka    : seulement si app.kafka.enabled=true (journal d'activite)
@Component
public class AppointmentPublisher {

    public static final String KAFKA_TOPIC = "appointment-events";

    private final RabbitTemplate rabbitTemplate;
    private final ObjectProvider<KafkaTemplate<String, String>> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final boolean kafkaEnabled;

    public AppointmentPublisher(RabbitTemplate rabbitTemplate,
                                ObjectProvider<KafkaTemplate<String, String>> kafkaTemplate,
                                ObjectMapper objectMapper,
                                @Value("${app.kafka.enabled:false}") boolean kafkaEnabled) {
        this.rabbitTemplate = rabbitTemplate;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.kafkaEnabled = kafkaEnabled;
    }

    public void publish(AppointmentEvent event) {
        // RabbitMQ
        try {
            rabbitTemplate.convertAndSend(AppConfig.EXCHANGE, AppConfig.ROUTING_KEY, event);
            System.out.println("Evenement publie (RabbitMQ) : " + event);
        } catch (Exception e) {
            System.err.println("Erreur de publication RabbitMQ : " + e.getMessage());
        }

        // Kafka (optionnel)
        if (kafkaEnabled) {
            try {
                KafkaTemplate<String, String> template = kafkaTemplate.getIfAvailable();
                if (template != null) {
                    template.send(KAFKA_TOPIC, String.valueOf(event.appointmentId()),
                            objectMapper.writeValueAsString(event));
                    System.out.println("Evenement publie (Kafka) : " + event);
                }
            } catch (Exception e) {
                System.err.println("Erreur de publication Kafka : " + e.getMessage());
            }
        }
    }
}
