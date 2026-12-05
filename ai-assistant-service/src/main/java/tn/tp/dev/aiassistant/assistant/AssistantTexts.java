package tn.tp.dev.aiassistant.assistant;

// Textes fixes du chatbot
final class AssistantTexts {

    private AssistantTexts() {
    }

    static final String GREETING = "Bonjour ! Je suis l'assistant de la clinique. "
            + "Décrivez-moi vos symptômes, ou demandez par exemple « liste des médecins », "
            + "« je cherche un cardiologue » ou « mes rendez-vous ».";

    static final String HELP = "Voici ce que je sais faire :\n"
            + "• Vous orienter selon vos symptômes (ex. « j'ai mal à la gorge »)\n"
            + "• Lister les médecins et leurs prochains créneaux (« liste des médecins »)\n"
            + "• Chercher une spécialité (« je cherche un dermatologue »)\n"
            + "• Voir les créneaux d'un médecin (« créneaux du Dr. Ahmed »)\n"
            + "• Afficher ou annuler vos rendez-vous (« mes rendez-vous »)\n"
            + "Pour réserver, cliquez simplement sur un créneau proposé.";
}
