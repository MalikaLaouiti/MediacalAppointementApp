package tn.tp.dev.aiassistant.triage;


import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TriageEngineTest {

    private final TriageEngine engine = new TriageEngine();

    @Test
    void chestPainIsAnEmergencyWith190() {
        TriageResult r = engine.analyze("J'ai une douleur thoracique très forte depuis ce matin");
        assertTrue(r.emergency());
        assertEquals(TriageResult.EMERGENCY, r.urgency());
        assertTrue(r.reply().contains("190"));
        assertEquals("LOCAL_SAFETY", r.source());
    }

    @Test
    void emergencyDetectionIgnoresAccentsAndCase() {
        assertTrue(engine.isEmergency("DIFFICULTÉ À RESPIRER"));
        assertTrue(engine.isEmergency("il est évanoui"));
        assertTrue(engine.isEmergency("je pense que c'est un AVC"));
        assertTrue(engine.isEmergency("I have chest pain"));
    }

    @Test
    void selfHarmGetsSafetyMessageNotAnAppointment() {
        TriageResult r = engine.analyze("je veux mourir");
        assertTrue(r.emergency());
        assertTrue(r.reply().contains("190"));
        assertTrue(r.reply().toLowerCase().contains("seul"));
    }

    @Test
    void ordinaryRequestsAreNotEmergencies() {
        assertFalse(engine.isEmergency("je veux prendre rendez-vous demain"));
        assertFalse(engine.isEmergency("j'ai des palpitations de temps en temps"));
        assertFalse(engine.isEmergency("avcxyz"));
    }

    @Test
    void routesToTheRightSpecialty() {
        assertEquals("Cardiologie", engine.analyze("j'ai des palpitations et ma tension est élevée").specialty());
        assertEquals("Dermatologie", engine.analyze("des boutons qui démangent sur la peau").specialty());
        assertEquals("ORL", engine.analyze("mal à la gorge et à l'oreille").specialty());
        assertEquals("Ophtalmologie", engine.analyze("mes yeux sont rouges").specialty());
        assertEquals("Gastro-entérologie", engine.analyze("nausée et diarrhée").specialty());
        assertEquals("Orthopédie", engine.analyze("douleur au genou après une chute").specialty());
    }

    @Test
    void ligatureInCoeurIsUnderstood() {
        assertEquals("Cardiologie", engine.analyze("mon cœur bat trop vite").specialty());
    }

    @Test
    void childWordsPointToPediatrics() {
        assertEquals("Pédiatrie", engine.analyze("mon fils a des boutons sur la peau").specialty());
        assertEquals("Pédiatrie", engine.analyze("my baby has a cough").specialty());
    }

    @Test
    void englishKeywordsWork() {
        assertEquals("Dermatologie", engine.analyze("I have a rash and it itches").specialty());
    }

    @Test
    void unknownOrEmptyInputFallsBackToGeneralMedicineWithoutCrashing() {
        assertEquals(TriageEngine.GENERAL, engine.analyze("bonjour").specialty());
        assertEquals(TriageEngine.GENERAL, engine.analyze("").specialty());
        assertEquals(TriageEngine.GENERAL, engine.analyze(null).specialty());
        assertEquals(TriageEngine.GENERAL, engine.analyze("عندي ألم").specialty());
        assertEquals(TriageEngine.GENERAL, engine.analyze("!!!???").specialty());
    }

    @Test
    void highFeverIsUrgentButNotEmergency() {
        TriageResult r = engine.analyze("j'ai une forte fièvre depuis hier");
        assertEquals(TriageResult.URGENT, r.urgency());
        assertFalse(r.emergency());
        assertTrue(engine.isUrgent("j'ai une forte fièvre"));
    }

    @Test
    void replyAlwaysStatesItIsNotADiagnosis() {
        assertTrue(engine.analyze("palpitations").reply().contains("pas un diagnostic"));
    }
}
