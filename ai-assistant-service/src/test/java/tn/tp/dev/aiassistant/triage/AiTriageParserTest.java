package tn.tp.dev.aiassistant.triage;


import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class AiTriageParserTest {

    private final AiTriageParser parser = new AiTriageParser(new ObjectMapper());
    private final List<String> allowed = List.of("Cardiologie", "Dermatologie", "Pediatrie");

    @Test
    void parsesCleanJson() {
        Optional<TriageResult> r = parser.parse(
                "{\"specialty\":\"Cardiologie\",\"urgency\":\"URGENT\",\"reply\":\"Consultez un cardiologue.\"}",
                allowed, "mock");
        assertTrue(r.isPresent());
        assertEquals("Cardiologie", r.get().specialty());
        assertEquals("URGENT", r.get().urgency());
        assertEquals("AI:mock", r.get().source());
    }

    @Test
    void parsesJsonWrappedInMarkdownAndProse() {
        String raw = "Bien sûr ! Voici ma réponse :\n```json\n{\"specialty\":\"Dermatologie\",\"urgency\":\"ROUTINE\","
                + "\"reply\":\"Un dermatologue peut vous aider.\"}\n```\nBonne journée.";
        Optional<TriageResult> r = parser.parse(raw, allowed, "mock");
        assertTrue(r.isPresent());
        assertEquals("Dermatologie", r.get().specialty());
    }

    @Test
    void specialtyMatchingIgnoresAccentsAndReturnsTheDoctorSpelling() {
        Optional<TriageResult> r = parser.parse(
                "{\"specialty\":\"Pédiatrie\",\"urgency\":\"ROUTINE\",\"reply\":\"ok\"}", allowed, "mock");
        assertEquals("Pediatrie", r.orElseThrow().specialty());
    }

    @Test
    void generalMedicineIsAlwaysAccepted() {
        Optional<TriageResult> r = parser.parse(
                "{\"specialty\":\"Médecine générale\",\"urgency\":\"ROUTINE\",\"reply\":\"ok\"}", allowed, "mock");
        assertEquals(TriageEngine.GENERAL, r.orElseThrow().specialty());
    }

    @Test
    void inventedSpecialtyIsRejected() {
        assertTrue(parser.parse("{\"specialty\":\"Astrologie\",\"urgency\":\"ROUTINE\",\"reply\":\"ok\"}",
                allowed, "mock").isEmpty());
    }

    @Test
    void invalidUrgencyBecomesRoutine() {
        Optional<TriageResult> r = parser.parse(
                "{\"specialty\":\"Cardiologie\",\"urgency\":\"BANANA\",\"reply\":\"ok\"}", allowed, "mock");
        assertEquals("ROUTINE", r.orElseThrow().urgency());
    }

    @Test
    void emergencyUrgencyIsFlagged() {
        Optional<TriageResult> r = parser.parse(
                "{\"specialty\":\"Cardiologie\",\"urgency\":\"emergency\",\"reply\":\"Appelez le 190.\"}", allowed, "mock");
        assertTrue(r.orElseThrow().emergency());
    }

    @Test
    void garbageAndIncompleteAnswersAreRejected() {
        assertTrue(parser.parse(null, allowed, "m").isEmpty());
        assertTrue(parser.parse("", allowed, "m").isEmpty());
        assertTrue(parser.parse("pas de json ici", allowed, "m").isEmpty());
        assertTrue(parser.parse("{ ceci n'est pas du json }", allowed, "m").isEmpty());
        assertTrue(parser.parse("{\"specialty\":\"Cardiologie\"}", allowed, "m").isEmpty());
        assertTrue(parser.parse("{\"reply\":\"ok\"}", allowed, "m").isEmpty());
        assertTrue(parser.parse("{\"specialty\":\"Cardiologie\",\"reply\":\"\"}", allowed, "m").isEmpty());
    }

    @Test
    void veryLongRepliesAreTruncated() {
        String longReply = "a".repeat(5000);
        Optional<TriageResult> r = parser.parse(
                "{\"specialty\":\"Cardiologie\",\"urgency\":\"ROUTINE\",\"reply\":\"" + longReply + "\"}", allowed, "m");
        assertTrue(r.orElseThrow().reply().length() <= AiTriageParser.MAX_REPLY_LENGTH + 3);
    }
}
