package tn.tp.dev.aiassistant.config;

import tn.tp.dev.aiassistant.appointment.AppointmentDirectory;
import tn.tp.dev.aiassistant.assistant.AssistantEngine;
import tn.tp.dev.aiassistant.doctor.DoctorDirectory;
import tn.tp.dev.aiassistant.triage.AiClient;
import tn.tp.dev.aiassistant.triage.AiTriageParser;
import tn.tp.dev.aiassistant.triage.TriageEngine;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Configuration
public class AssistantConfig {

    // RestTemplate avec resolution des noms de services via Eureka (http://doctor-service)
    @Bean
    @LoadBalanced
    public RestTemplate restTemplate(RestTemplateBuilder builder) {
        return builder.build();
    }

    /**
     * Fournisseurs d'IA, essayes dans l'ordre :
     *  1. celui configure avec une cle (ai.api-key / variable AI_API_KEY) : Groq par defaut, ou Gemini, OpenRouter...
     *  2. un acces public sans cle (Pollinations), tente en best-effort
     *  3. si aucun ne repond : moteur de triage local (l'assistant reste operationnel)
     */
    @Bean
    public AiClient aiClient(ObjectMapper mapper,
                             @Value("${ai.enabled:true}") boolean enabled,
                             @Value("${ai.api-key:}") String apiKey,
                             @Value("${ai.url:https://api.groq.com/openai/v1/chat/completions}") String url,
                             @Value("${ai.model:llama-3.3-70b-versatile}") String model,
                             @Value("${ai.keyless-fallback:true}") boolean keylessFallback,
                             @Value("${ai.keyless-url:https://text.pollinations.ai/openai}") String keylessUrl,
                             @Value("${ai.keyless-model:openai}") String keylessModel,
                             @Value("${ai.timeout-seconds:15}") int timeoutSeconds,
                             @Value("${ai.cooldown-seconds:60}") int cooldownSeconds) {
        List<AiClient.Provider> providers = new ArrayList<>();
        if (enabled) {
            if (apiKey != null && !apiKey.isBlank()) {
                providers.add(new AiClient.Provider("configured", url, model, apiKey));
            }
            if (keylessFallback) {
                providers.add(new AiClient.Provider("keyless", keylessUrl, keylessModel, ""));
            }
        }
        return new AiClient(providers, mapper, Duration.ofSeconds(timeoutSeconds), Duration.ofSeconds(cooldownSeconds));
    }

    @Bean
    public TriageEngine triageEngine() {
        return new TriageEngine();
    }

    @Bean
    public AiTriageParser aiTriageParser(ObjectMapper mapper) {
        return new AiTriageParser(mapper);
    }

    @Bean
    public AssistantEngine assistantEngine(DoctorDirectory directory, AiClient aiClient, TriageEngine triage,
                                           AiTriageParser parser, AppointmentDirectory appointmentDirectory) {
        return new AssistantEngine(directory, aiClient, triage, parser, appointmentDirectory);
    }
}
