package tn.tp.dev.aiassistant.triage;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Collection;
import java.util.Optional;

/**
 * Transforme la reponse brute de l'IA en TriageResult VALIDE.
 * Une IA peut renvoyer du JSON entoure de texte ou de balises markdown, une specialite inventee, etc. :
 * tout ce qui n'est pas valide est rejete (Optional.empty()) et l'assistant retombe sur le moteur local.
 */
public class AiTriageParser {

    static final int MAX_REPLY_LENGTH = 700;

    private final ObjectMapper mapper;

    public AiTriageParser(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public Optional<TriageResult> parse(String raw, Collection<String> allowedSpecialties, String provider) {
        if (raw == null) {
            return Optional.empty();
        }
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return Optional.empty();
        }
        try {
            JsonNode json = mapper.readTree(raw.substring(start, end + 1));
            String reply = json.path("reply").asText("").trim();
            String specialtyRaw = json.path("specialty").asText("").trim();
            String urgencyRaw = json.path("urgency").asText("").trim().toUpperCase();
            if (reply.isEmpty() || specialtyRaw.isEmpty()) {
                return Optional.empty();
            }
            String specialty = SpecialtyMatcher.resolve(specialtyRaw, allowedSpecialties);
            if (specialty == null) {
                return Optional.empty();
            }
            String urgency = switch (urgencyRaw) {
                case TriageResult.EMERGENCY, TriageResult.URGENT, TriageResult.ROUTINE -> urgencyRaw;
                default -> TriageResult.ROUTINE;
            };
            if (reply.length() > MAX_REPLY_LENGTH) {
                reply = reply.substring(0, MAX_REPLY_LENGTH).trim() + "...";
            }
            return Optional.of(new TriageResult(specialty, urgency, reply,
                    TriageResult.EMERGENCY.equals(urgency), "AI:" + provider));
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
