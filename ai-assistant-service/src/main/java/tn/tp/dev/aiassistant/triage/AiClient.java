package tn.tp.dev.aiassistant.triage;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Client pour n'importe quelle API de chat "compatible OpenAI" (Groq, Gemini, OpenRouter, Pollinations...).
 * Les fournisseurs sont essayes dans l'ordre. Un fournisseur qui echoue est mis en pause (cooldown)
 * pour ne pas ralentir chaque requete suivante.
 */
public class AiClient {

    private static final System.Logger LOG = System.getLogger(AiClient.class.getName());

    /** apiKey peut etre vide (fournisseur sans cle). */
    public record Provider(String name, String url, String model, String apiKey) {
    }

    public record Answer(String content, String provider) {
    }

    private final List<Provider> providers;
    private final ObjectMapper mapper;
    private final Duration timeout;
    private final Duration cooldown;
    private final LongSupplier clockMillis;
    private final HttpClient http;
    private final Map<String, Long> pausedUntil = new ConcurrentHashMap<>();

    public AiClient(List<Provider> providers, ObjectMapper mapper, Duration timeout, Duration cooldown) {
        this(providers, mapper, timeout, cooldown, System::currentTimeMillis);
    }

    public AiClient(List<Provider> providers, ObjectMapper mapper, Duration timeout, Duration cooldown,
             LongSupplier clockMillis) {
        this.providers = List.copyOf(providers);
        this.mapper = mapper;
        this.timeout = timeout;
        this.cooldown = cooldown;
        this.clockMillis = clockMillis;
        this.http = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public List<String> providerNames() {
        return providers.stream().map(Provider::name).toList();
    }

    /** Premiere reponse valide parmi les fournisseurs, ou Optional.empty() si aucun ne repond. */
    public Optional<Answer> complete(String systemPrompt, String userMessage) {
        for (Provider provider : providers) {
            if (pausedUntil.getOrDefault(provider.name(), 0L) > clockMillis.getAsLong()) {
                continue;
            }
            try {
                String content = call(provider, systemPrompt, userMessage);
                if (content != null && !content.isBlank()) {
                    return Optional.of(new Answer(content, provider.name()));
                }
                LOG.log(System.Logger.Level.WARNING, "IA {0} : reponse vide", provider.name());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return Optional.empty();
            } catch (Exception e) {
                LOG.log(System.Logger.Level.WARNING, "IA {0} indisponible : {1}", provider.name(), e.toString());
            }
            pausedUntil.put(provider.name(), clockMillis.getAsLong() + cooldown.toMillis());
        }
        return Optional.empty();
    }

    private String call(Provider provider, String systemPrompt, String userMessage) throws Exception {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", provider.model());
        body.put("temperature", 0.2);
        body.put("max_tokens", 500);
        ArrayNode messages = body.putArray("messages");
        messages.addObject().put("role", "system").put("content", systemPrompt);
        messages.addObject().put("role", "user").put("content", userMessage);

        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(provider.url()))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
        if (provider.apiKey() != null && !provider.apiKey().isBlank()) {
            request.header("Authorization", "Bearer " + provider.apiKey());
        }

        HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() / 100 != 2) {
            throw new IllegalStateException("HTTP " + response.statusCode());
        }
        JsonNode root = mapper.readTree(response.body());
        JsonNode content = root.path("choices").path(0).path("message").path("content");
        return content.isTextual() ? content.asText() : null;
    }
}
