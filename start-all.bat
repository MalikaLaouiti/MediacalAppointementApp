@echo off
REM Demarre tous les services (Maven requis). Avant : XAMPP (MySQL) + "docker compose up -d".
start "discovery-server" cmd /k "cd discovery-server && mvn spring-boot:run"
timeout /t 25
start "auth-service" cmd /k "cd auth-service && mvn spring-boot:run"
start "doctor-service" cmd /k "cd doctor-service && mvn spring-boot:run"
start "appointment-service" cmd /k "cd appointment-service && mvn spring-boot:run"
start "notification-service" cmd /k "cd notification-service && mvn spring-boot:run"
start "ai-assistant-service" cmd /k "cd ai-assistant-service && mvn spring-boot:run"
timeout /t 30
start "api-gateway" cmd /k "cd api-gateway && mvn spring-boot:run"
echo Ouvrez http://localhost:8888 dans quelques instants.
