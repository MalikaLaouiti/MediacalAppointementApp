# MediRDV – Plateforme de rendez-vous médicaux (microservices)

Spring Boot 3.3.2 · Spring Cloud 2023.0.3 · JDK 21 · MySQL (XAMPP) · RabbitMQ · Kafka (optionnel)

## Architecture

| Service | Port | Rôle | Base MySQL |
|---|---|---|---|
| discovery-server | 8761 | Eureka | – |
| api-gateway | 8888 | Point d'entrée unique **+ interface web** | – |
| auth-service | 8081 | Inscription, connexion, JWT (mots de passe BCrypt) | auth_db |
| doctor-service | 8082 | Médecins + créneaux, **producteur du contrat** | doctor_db |
| appointment-service | 8083 | Réserver / annuler, publie les événements | appointment_db |
| notification-service | 8084 | **WebFlux**, consomme RabbitMQ (+ Kafka) | notification_db |
| ai-assistant-service | 8085 | **Chatbot** connecté aux données + triage des symptômes | – |

Chaque microservice a sa propre base (bonne pratique). Le chatbot lit les données **via les services** (REST + JWT du patient).

## Exigences du sujet
- 6 microservices, Gateway + Eureka, JWT partout
- Asynchrone : RabbitMQ (notifications) + Kafka (journal d'activité, optionnel)
- WebFlux : notification-service
- Test de contrat : doctor-service (producteur) → appointment-service (consommateur)

## Lancer le projet
1. **XAMPP** : démarrer MySQL (utilisateur `root`, sans mot de passe). Les bases se créent toutes seules.
2. `docker compose up -d` (RabbitMQ, et Kafka si besoin).
3. Démarrer dans l'ordre : discovery-server → auth, doctor, appointment, notification, ai-assistant → api-gateway
   (ou double-clic sur `start-all.bat`, ou lancer chaque projet depuis IntelliJ).
4. Ouvrir **http://localhost:8888**

Comptes : `patient` / `1234` et `admin` / `1234` (stockés en base, mot de passe haché). On peut aussi créer un compte (onglet Inscription) et se connecter avec son email.
Pour passer un compte en ADMIN : voir `database/create_databases.sql`.

Mot de passe MySQL différent ? Modifier `spring.datasource.password` dans les `application.yml` (auth, doctor, appointment, notification).

## Fonctionnalités
- **Patient** : chercher un médecin, voir les créneaux libres, réserver, annuler, notifications.
- **Admin** : tableau de bord, ajouter/supprimer médecins et créneaux, tous les rendez-vous, journal Kafka.
- **Chatbot** (bulle 💬) : « liste des médecins », « je cherche un cardiologue », « créneaux du Dr. Salma », « mes rendez-vous », « annuler mon rendez-vous », ou des symptômes (« j'ai mal à la gorge »). Réservation en un clic. Urgences vitales → message 190 (SAMU). Optionnel : clé IA gratuite `AI_API_KEY` (https://console.groq.com/keys) ; sans clé, le moteur local fonctionne.

## Activer Kafka (optionnel)
`docker compose up -d`, puis démarrer **appointment-service** et **notification-service** avec la variable `KAFKA_ENABLED=true`
(IntelliJ : Run > Edit Configurations > Environment variables). L'onglet « Journal Kafka » (admin) se remplit.

## Test de contrat
1. `cd doctor-service` puis `mvn clean install` (génère les tests, publie le stub)
2. `cd appointment-service` puis `mvn test` (utilise le stub et une base H2 de test : MySQL non requis)
Tests du chatbot : `cd ai-assistant-service` puis `mvn test`.

## Erreurs fréquentes
- *Communications link failure* : MySQL n'est pas démarré dans XAMPP.
- Notifications absentes : RabbitMQ non démarré.
- 401 : session expirée (1 h), se reconnecter.
