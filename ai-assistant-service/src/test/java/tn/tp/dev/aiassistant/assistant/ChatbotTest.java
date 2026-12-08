package tn.tp.dev.aiassistant.assistant;

import tn.tp.dev.aiassistant.appointment.AppointmentDirectory;
import tn.tp.dev.aiassistant.appointment.AppointmentInfo;
import tn.tp.dev.aiassistant.doctor.DoctorDirectory;
import tn.tp.dev.aiassistant.doctor.DoctorInfo;
import tn.tp.dev.aiassistant.doctor.SlotInfo;
import tn.tp.dev.aiassistant.triage.TriageEngine;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Teste le chatbot "base de donnees" avec un annuaire et des rendez-vous factices (sans reseau, sans Spring). */
class ChatbotTest {

    private static final String JWT = "Bearer faux-token";

    private final List<DoctorInfo> doctors = List.of(
            new DoctorInfo(1L, "Dr. Ahmed Ben Ali", "Cardiologie"),
            new DoctorInfo(2L, "Dr. Salma Trabelsi", "Dermatologie"));

    private final DoctorDirectory directory = new DoctorDirectory() {
        @Override
        public List<DoctorInfo> doctors(String authHeader) {
            return doctors;
        }

        @Override
        public List<SlotInfo> availableSlots(Long doctorId, String authHeader) {
            if (doctorId == 1L) {
                return List.of(
                        new SlotInfo(11L, 1L, "2026-12-07T10:00:00", false),
                        new SlotInfo(10L, 1L, "2026-12-07T09:00:00", false),
                        new SlotInfo(12L, 1L, "2026-12-07T11:00:00", true));
            }
            return List.of();
        }
    };

    private final AppointmentDirectory appointments =
            auth -> List.of(new AppointmentInfo(5L, "Dr. Ahmed Ben Ali", "2026-12-07T09:00", "CONFIRMED"));

    private final Chatbot bot = new Chatbot(directory, appointments, new TriageEngine());

    private ChatResponse ask(String message) {
        return bot.tryAnswer(message, JWT, doctors, false);
    }

    @Test
    void greetingGetsAWelcomeMessage() {
        ChatResponse r = ask("Bonjour");
        assertEquals("BOT", r.source());
        assertTrue(r.reply().contains("Bonjour"));
    }

    @Test
    void doctorListShowsRealDoctorsAndTheirNextFreeSlot() {
        ChatResponse r = ask("liste des médecins");
        assertTrue(r.reply().contains("Dr. Ahmed Ben Ali"));
        assertTrue(r.reply().contains("Dr. Salma Trabelsi"));
        assertTrue(r.reply().contains("07/12/2026 à 09:00"), "prochain creneau du Dr Ahmed");
        assertTrue(r.reply().contains("aucun créneau libre"), "le Dr Salma n'a pas de creneau");
    }

    @Test
    void specialtyRequestSuggestsFreeSlotsSortedAndWithoutBookedOnes() {
        ChatResponse r = ask("je cherche un cardiologue");
        assertEquals(2, r.suggestions().size());
        assertEquals(10L, r.suggestions().get(0).slotId());
        assertEquals(11L, r.suggestions().get(1).slotId());
    }

    @Test
    void doctorNameRequestShowsThatDoctorsSlots() {
        ChatResponse r = ask("créneaux du Dr Ahmed");
        assertEquals(2, r.suggestions().size());
        assertEquals(1L, r.suggestions().get(0).doctorId());
    }

    @Test
    void doctorWithoutSlotsIsExplained() {
        ChatResponse r = ask("créneaux du Dr Salma");
        assertTrue(r.suggestions().isEmpty());
        assertTrue(r.reply().contains("aucun créneau libre"));
    }

    @Test
    void myAppointmentsAreReturned() {
        ChatResponse r = ask("mes rendez-vous");
        assertEquals(1, r.appointments().size());
        assertEquals(5L, r.appointments().get(0).id());
    }

    @Test
    void appointmentServiceDownIsExplained() {
        Chatbot broken = new Chatbot(directory, auth -> {
            throw new IllegalStateException("down");
        }, new TriageEngine());
        ChatResponse r = broken.tryAnswer("mes rendez-vous", JWT, doctors, false);
        assertTrue(r.reply().contains("indisponible"));
    }

    @Test
    void symptomsAreLeftToTheTriageEngine() {
        assertNull(ask("j'ai mal à la gorge"));
        assertNull(ask("bonjour je me sens fatigué depuis hier"));
    }

    @Test
    void doctorDirectoryDownIsExplained() {
        ChatResponse r = bot.tryAnswer("liste des médecins", JWT, List.of(), true);
        assertTrue(r.reply().contains("indisponible"));
    }

    @Test
    void doctorInfoRequestShowsProfileThenSlots() {
        List<DoctorInfo> docs = List.of(new DoctorInfo(1L, "Dr. Ahmed Ben Ali", "Cardiologie", "71 000 000", "Tunis",
                "Spécialiste du cœur.", 12, new java.math.BigDecimal("60.00")));
        ChatResponse r = new Chatbot(directory, appointments, new TriageEngine())
                .tryAnswer("infos sur Dr Ahmed", JWT, docs, false);
        assertTrue(r.reply().contains("Expérience : 12 ans"));
        assertTrue(r.reply().contains("Tarif : 60 TND"));
        assertTrue(r.reply().contains("Téléphone : 71 000 000"));
        assertTrue(r.reply().contains("Spécialiste du cœur."));
        assertEquals(2, r.suggestions().size(), "les creneaux restent proposes apres la fiche");
    }

    @Test
    void doctorSlotsRequestStaysSlotsOnly() {
        ChatResponse r = ask("créneaux du Dr Ahmed");
        assertTrue(r.reply().startsWith("Voici les prochains créneaux libres de Dr. Ahmed"));
    }

    @Test
    void specialtyDoctorsAreRankedByNumberOfAppointments() {
        List<DoctorInfo> cardios = List.of(new DoctorInfo(1L, "Dr. Ahmed Ben Ali", "Cardiologie"),
                new DoctorInfo(3L, "Dr. Karim Popular", "Cardiologie"));
        AppointmentDirectory withStats = new AppointmentDirectory() {
            public List<AppointmentInfo> myAppointments(String a) { return List.of(); }
            public java.util.Map<Long, Long> doctorPopularity(String a) { return java.util.Map.of(1L, 2L, 3L, 9L); }
        };
        ChatResponse r = new Chatbot(directory, withStats, new TriageEngine())
                .tryAnswer("je cherche un cardiologue", JWT, cardios, false);
        int popular = r.reply().indexOf("1. Dr. Karim Popular — 9");
        int other = r.reply().indexOf("2. Dr. Ahmed Ben Ali — 2");
        assertTrue(popular >= 0 && other > popular, r.reply());
    }
}
