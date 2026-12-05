package tn.tp.dev.aiassistant.assistant;

import tn.tp.dev.aiassistant.triage.AiClient;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/assistant")
public class AssistantController {

    static final int MAX_MESSAGE_LENGTH = 1000;

    private final AssistantEngine engine;
    private final AiClient aiClient;

    public AssistantController(AssistantEngine engine, AiClient aiClient) {
        this.engine = engine;
        this.aiClient = aiClient;
    }

    // POST /assistant/chat  { "message": "j'ai des boutons qui me demangent depuis 3 jours" }
    @PostMapping("/chat")
    public ChatResponse chat(@RequestBody ChatRequest request,
                             @RequestHeader("Authorization") String authHeader) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "message obligatoire");
        }
        if (request.message().length() > MAX_MESSAGE_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "message trop long (" + MAX_MESSAGE_LENGTH + " caracteres maximum)");
        }
        return engine.chat(request.message(), authHeader);
    }

    // GET /assistant/status : fournisseurs d'IA actifs (jamais la cle) ; "local" = moteur de secours toujours actif
    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of("status", "UP", "aiProviders", aiClient.providerNames(), "fallback", "local");
    }
}
