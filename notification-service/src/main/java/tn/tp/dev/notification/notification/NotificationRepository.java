package tn.tp.dev.notification.notification;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findAllByOrderByIdDesc();

    List<Notification> findByPatientUsernameOrderByIdDesc(String patientUsername);
}
