package tn.tp.dev.aiassistant.assistant;

import tn.tp.dev.aiassistant.appointment.AppointmentDirectory;
import tn.tp.dev.aiassistant.appointment.AppointmentInfo;
import tn.tp.dev.aiassistant.doctor.DoctorDirectory;
import tn.tp.dev.aiassistant.doctor.DoctorInfo;
import tn.tp.dev.aiassistant.doctor.SlotInfo;
import tn.tp.dev.aiassistant.triage.SpecialtyMatcher;
import tn.tp.dev.aiassistant.triage.Suggestion;
import tn.tp.dev.aiassistant.triage.TriageEngine;
import tn.tp.dev.aiassistant.triage.TriageResult;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Partie "chatbot" : repond aux questions precises avec les VRAIES donnees de la base
 * (medecins, creneaux libres, rendez-vous du patient), en passant par les microservices.
 *
 * Exemples compris :
 *  - "bonjour", "aide"
 *  - "liste des medecins", "quelles specialites ?"
 *  - "je cherche un cardiologue", "creneaux du Dr Salma"
 *  - "mes rendez-vous", "annuler mon rendez-vous"
 *  - "je veux un rendez-vous" (prochains creneaux libres)
 *
 * Si le message ne correspond a aucune de ces demandes, tryAnswer renvoie null
 * et c'est l'analyse des symptomes (IA + moteur local) qui repond.
 */
public class Chatbot {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");

    static final int MAX_DOCTORS = 3;
    static final int MAX_SLOTS_PER_DOCTOR = 3;
    static final int MAX_SLOTS_OF_ONE_DOCTOR = 6;
    static final int MAX_NEXT_SLOTS = 6;

    private final DoctorDirectory doctorDirectory;
    private final AppointmentDirectory appointmentDirectory;
    private final TriageEngine triage;

    public Chatbot(DoctorDirectory doctorDirectory, AppointmentDirectory appointmentDirectory, TriageEngine triage) {
        this.doctorDirectory = doctorDirectory;
        this.appointmentDirectory = appointmentDirectory;
        this.triage = triage;
    }

    /** Renvoie une reponse, ou null si le message n'est pas une question "base de donnees". */
    public ChatResponse tryAnswer(String message, String authHeader, List<DoctorInfo> doctors, boolean directoryDown) {
        String text = TriageEngine.normalize(message);
        if (text.isEmpty()) {
            return null;
        }
        String padded = " " + text + " ";
        String[] words = text.split(" ");
        // Le message decrit-il des symptomes ? (alors c'est le triage qui doit repondre)
        boolean symptoms = !TriageEngine.GENERAL.equals(triage.analyze(message).specialty());

        // 1. Salutations et remerciements (messages tres courts seulement)
        if (words.length <= 3 && isOneOf(words[0], "bonjour", "salut", "bonsoir", "hello", "hi", "salam", "coucou", "ahla")) {
            return say(AssistantTexts.GREETING);
        }
        if (words.length <= 3 && isOneOf(words[0], "merci", "thanks", "thx")) {
            return say("Avec plaisir ! N'hésitez pas si vous avez une autre question.");
        }

        // 2. Aide
        if (isOneOf(text, "aide", "help", "menu", "que sais tu faire", "que peux tu faire", "tu peux faire quoi")
                || has(padded, "que peux tu", "que sais tu", "tu sers a quoi")) {
            return say(AssistantTexts.HELP);
        }

        // 3. Mes rendez-vous / annuler un rendez-vous
        boolean aboutAppointment = has(padded, "rendez", "rdv", "reservation");
        if (has(padded, "annul", "supprim") && aboutAppointment) {
            return myAppointments(authHeader, "Voici vos rendez-vous. Cliquez sur « Annuler » sur celui que vous souhaitez annuler :");
        }
        if (has(padded, "mes rendez", "mes rdv", "mon rendez", "mon rdv", "mes reservation", "my appointment")) {
            return myAppointments(authHeader, null);
        }

        // 4. Les questions suivantes ont besoin de l'annuaire des medecins
        if (directoryDown) {
            if (has(padded, "medecin", "docteur", "specialite", "creneau", "disponib")) {
                return say("L'annuaire des médecins est momentanément indisponible, réessayez dans un instant.");
            }
            return null;
        }

        // 5. Un medecin precis ("creneaux du Dr Salma", "Trabelsi")
        DoctorInfo doctor = findDoctorByName(text, doctors);
        if (doctor != null) {
            boolean wantsSlots = has(padded, "creneau", "disponib", "libre", "prochain", "reserver", "rdv", "rendez");
            boolean wantsInfo = has(padded, "info", "presente", "parle", "qui est", "tarif", "prix", "combien", "adresse",
                    "telephone", "contact", "experience", "bio", "detail", "fiche", "renseign");
            return wantsSlots && !wantsInfo ? slotsOfDoctor(doctor, authHeader) : doctorProfile(doctor, authHeader);
        }

        // 6. Une specialite precise ("je cherche un cardiologue")
        String specialty = findSpecialty(text, padded, doctors);
        if (specialty != null) {
            return doctorsOfSpecialty(specialty, doctors, authHeader);
        }

        // 7. Liste des specialites
        if (has(padded, "specialite")) {
            List<String> all = specialties(doctors);
            return say(all.isEmpty() ? "Aucune spécialité n'est disponible pour le moment."
                    : "Spécialités disponibles : " + String.join(", ", all) + ". "
                    + "Dites par exemple « je cherche un " + all.get(0).toLowerCase() + " » pour voir les créneaux.");
        }

        // 8. Les demandes generales ne s'appliquent que si le message ne parle pas de symptomes
        if (!symptoms) {
            boolean askDoctors = has(padded, "medecin", "docteur", "doctor", "praticien")
                    && has(padded, "liste", "quels", "quel", "tous", "avez", "disponible", "voir", "afficher", "il y a", "equipe");
            if (askDoctors) {
                return listDoctors(doctors, authHeader);
            }
            boolean askSlots = has(padded, "creneau", "disponibilit", "prochain", "libre", "rendez", "rdv", "reserver", "consulter");
            if (askSlots) {
                return nextSlots(doctors, authHeader);
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ reponses

    private ChatResponse myAppointments(String authHeader, String intro) {
        if (appointmentDirectory == null) {
            return say("La consultation des rendez-vous n'est pas disponible pour le moment.");
        }
        List<AppointmentInfo> list;
        try {
            list = appointmentDirectory.myAppointments(authHeader);
        } catch (RuntimeException e) {
            return say("Le service des rendez-vous est momentanément indisponible, réessayez dans un instant.");
        }
        if (list.isEmpty()) {
            return say("Vous n'avez aucun rendez-vous pour le moment. Dites « je veux un rendez-vous » pour voir les créneaux libres.");
        }
        List<AppointmentInfo> shown = list.size() > 10 ? list.subList(0, 10) : list;
        long confirmed = list.stream().filter(a -> "CONFIRMED".equals(a.status())).count();
        String reply = intro != null ? intro
                : "Vous avez " + list.size() + " rendez-vous (" + confirmed + " confirmé(s)) :";
        return new ChatResponse(reply, null, TriageResult.ROUTINE, "BOT", List.of(), new ArrayList<>(shown), null);
    }

    private ChatResponse slotsOfDoctor(DoctorInfo doctor, String authHeader) {
        List<Suggestion> slots = freeSlots(doctor, authHeader, MAX_SLOTS_OF_ONE_DOCTOR);
        if (slots == null) {
            return say("Je n'arrive pas à lire les créneaux de " + doctor.name() + " pour le moment, réessayez dans un instant.");
        }
        if (slots.isEmpty()) {
            return say(doctor.name() + " (" + doctor.specialty() + ") n'a aucun créneau libre pour le moment.");
        }
        return withSlots("Voici les prochains créneaux libres de " + doctor.name() + " (" + doctor.specialty() + ") :", slots);
    }

    /** Fiche d'un medecin : infos pratiques + nombre de rendez-vous + prochains creneaux. */
    private ChatResponse doctorProfile(DoctorInfo d, String authHeader) {
        StringBuilder reply = new StringBuilder(d.name() + " — " + d.specialty());
        if (d.experienceYears() != null && d.experienceYears() > 0) {
            reply.append("\n• Expérience : ").append(d.experienceYears()).append(" ans");
        }
        if (d.consultationFee() != null && d.consultationFee().signum() > 0) {
            reply.append("\n• Tarif : ").append(d.consultationFee().stripTrailingZeros().toPlainString()).append(" TND");
        }
        if (d.phone() != null && !d.phone().isBlank()) {
            reply.append("\n• Téléphone : ").append(d.phone());
        }
        if (d.address() != null && !d.address().isBlank()) {
            reply.append("\n• Adresse : ").append(d.address());
        }
        long count = popularity(authHeader).getOrDefault(d.id(), 0L);
        reply.append("\n• Rendez-vous pris : ").append(count);
        if (d.bio() != null && !d.bio().isBlank()) {
            reply.append("\n\n").append(d.bio());
        }
        List<Suggestion> slots = freeSlots(d, authHeader, MAX_SLOTS_OF_ONE_DOCTOR);
        if (slots == null || slots.isEmpty()) {
            reply.append("\n\nAucun créneau libre pour le moment.");
            return say(reply.toString());
        }
        return withSlots(reply.append("\n\nProchains créneaux libres :").toString(), slots);
    }

    /** Medecins d'une specialite, classes par nombre de rendez-vous (les plus consultes d'abord). */
    List<DoctorInfo> rankDoctors(String specialty, List<DoctorInfo> doctors, Map<Long, Long> counts) {
        return doctors.stream()
                .filter(d -> SpecialtyMatcher.same(d.specialty(), specialty))
                .sorted(Comparator.comparing((DoctorInfo d) -> counts.getOrDefault(d.id(), 0L)).reversed()
                        .thenComparing(DoctorInfo::name))
                .toList();
    }

    /** "1. Dr. X — 9 rendez-vous · 60 TND · 12 ans d'experience" */
    static String doctorLine(int rank, DoctorInfo d, Map<Long, Long> counts) {
        StringBuilder line = new StringBuilder(rank + ". " + d.name() + " — " + counts.getOrDefault(d.id(), 0L) + " rendez-vous");
        if (d.consultationFee() != null && d.consultationFee().signum() > 0) {
            line.append(" · ").append(d.consultationFee().stripTrailingZeros().toPlainString()).append(" TND");
        }
        if (d.experienceYears() != null && d.experienceYears() > 0) {
            line.append(" · ").append(d.experienceYears()).append(" ans d'expérience");
        }
        return line.toString();
    }

    private ChatResponse doctorsOfSpecialty(String specialty, List<DoctorInfo> doctors, String authHeader) {
        Map<Long, Long> counts = popularity(authHeader);
        List<DoctorInfo> ranked = rankDoctors(specialty, doctors, counts);
        if (ranked.isEmpty()) {
            return say("Je n'ai aucun médecin en " + specialty + " pour le moment. Spécialités disponibles : "
                    + String.join(", ", specialties(doctors)) + ".");
        }
        StringBuilder intro = new StringBuilder("En " + specialty + " (classés par nombre de rendez-vous) :");
        List<Suggestion> suggestions = new ArrayList<>();
        int shown = 0;
        for (int i = 0; i < ranked.size(); i++) {
            intro.append("\n").append(doctorLine(i + 1, ranked.get(i), counts));
            if (shown < MAX_DOCTORS) {
                List<Suggestion> slots = freeSlots(ranked.get(i), authHeader, MAX_SLOTS_PER_DOCTOR);
                if (slots != null && !slots.isEmpty()) {
                    suggestions.addAll(slots);
                    shown++;
                }
            }
        }
        if (suggestions.isEmpty()) {
            return say(intro + "\nAucun créneau libre pour le moment.");
        }
        return withSlots(intro + "\nProchains créneaux libres :", suggestions);
    }

    /** doctorId -> nombre de rendez-vous confirmes ; vide si le service est indisponible. */
    Map<Long, Long> popularity(String authHeader) {
        if (appointmentDirectory == null) {
            return Map.of();
        }
        try {
            return appointmentDirectory.doctorPopularity(authHeader);
        } catch (RuntimeException e) {
            return Map.of();
        }
    }

    private ChatResponse listDoctors(List<DoctorInfo> doctors, String authHeader) {
        if (doctors.isEmpty()) {
            return say("Aucun médecin n'est enregistré pour le moment.");
        }
        StringBuilder reply = new StringBuilder("Nos médecins (" + doctors.size() + ") :");
        for (DoctorInfo doctor : doctors) {
            List<Suggestion> next = freeSlots(doctor, authHeader, 1);
            reply.append("\n• ").append(doctor.name()).append(" — ").append(doctor.specialty());
            if (next == null) {
                reply.append(" (créneaux indisponibles)");
            } else if (next.isEmpty()) {
                reply.append(" (aucun créneau libre)");
            } else {
                reply.append(" (prochain créneau : ").append(formatDate(next.get(0).dateTime())).append(")");
            }
        }
        reply.append("\nDites par exemple « créneaux de ").append(doctors.get(0).name())
                .append(" » pour réserver.");
        return say(reply.toString());
    }

    private ChatResponse nextSlots(List<DoctorInfo> doctors, String authHeader) {
        List<Suggestion> all = new ArrayList<>();
        for (DoctorInfo doctor : doctors) {
            List<Suggestion> slots = freeSlots(doctor, authHeader, MAX_NEXT_SLOTS);
            if (slots != null) {
                all.addAll(slots);
            }
        }
        all.sort(Comparator.comparing(Suggestion::dateTime));
        if (all.isEmpty()) {
            return say("Aucun créneau libre pour le moment.");
        }
        List<Suggestion> first = all.size() > MAX_NEXT_SLOTS ? all.subList(0, MAX_NEXT_SLOTS) : all;
        return withSlots("Voici les prochains créneaux libres, toutes spécialités confondues :", new ArrayList<>(first));
    }

    // ------------------------------------------------------------------ outils

    /** Creneaux libres d'un medecin (tries). Renvoie null si doctor-service ne repond pas. */
    List<Suggestion> freeSlots(DoctorInfo doctor, String authHeader, int limit) {
        try {
            return doctorDirectory.availableSlots(doctor.id(), authHeader).stream()
                    .filter(s -> !s.booked() && s.dateTime() != null)
                    .sorted(Comparator.comparing(SlotInfo::dateTime))
                    .limit(limit)
                    .map(s -> new Suggestion(doctor.id(), doctor.name(), doctor.specialty(), s.id(), s.dateTime()))
                    .toList();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private DoctorInfo findDoctorByName(String text, List<DoctorInfo> doctors) {
        String padded = " " + text + " ";
        for (DoctorInfo doctor : doctors) {
            for (String part : TriageEngine.normalize(doctor.name()).split(" ")) {
                // on ignore "dr", "ben", "ali"... (mots trop courts) : il faut au moins 4 lettres
                if (part.length() >= 4 && padded.contains(" " + part + " ")) {
                    return doctor;
                }
            }
        }
        return null;
    }

    /** Cherche une specialite dans le message : "cardiologie", "cardiologue", "pediatre", "orl"... */
    private String findSpecialty(String text, String padded, List<DoctorInfo> doctors) {
        for (String specialty : specialties(doctors)) {
            String name = TriageEngine.normalize(specialty);
            if (name.startsWith("medecine generale")) {
                if (has(padded, "generaliste", "medecine generale", "medecin generaliste")) {
                    return specialty;
                }
            } else if (name.length() <= 4) {
                if (padded.contains(" " + name + " ")) {      // "orl" : mot entier
                    return specialty;
                }
            } else if (text.contains(name.substring(0, Math.min(6, name.length())))) {
                return specialty;                              // "cardio" -> cardiologue / cardiologie
            }
        }
        return null;
    }

    private List<String> specialties(List<DoctorInfo> doctors) {
        return doctors.stream().map(DoctorInfo::specialty)
                .filter(s -> s != null && !s.isBlank()).distinct().toList();
    }

    private ChatResponse withSlots(String reply, List<Suggestion> suggestions) {
        return new ChatResponse(reply, null, TriageResult.ROUTINE, "BOT", suggestions, List.of(), null);
    }

    private ChatResponse say(String reply) {
        return new ChatResponse(reply, null, TriageResult.ROUTINE, "BOT", List.of(), List.of(), null);
    }

    private static String formatDate(String iso) {
        try {
            return LocalDateTime.parse(iso).format(FORMAT);
        } catch (RuntimeException e) {
            return iso;
        }
    }

    private static boolean isOneOf(String value, String... options) {
        for (String option : options) {
            if (value.equals(option)) {
                return true;
            }
        }
        return false;
    }

    /** Vrai si le texte (entoure d'espaces) contient un des mots-cles au debut d'un mot. */
    private static boolean has(String paddedText, String... keywords) {
        for (String keyword : keywords) {
            if (paddedText.contains(" " + keyword)) {
                return true;
            }
        }
        return false;
    }
}
