package ma.btptender.notification.repository;

import java.util.List;
import ma.btptender.notification.entity.Notification;
import ma.btptender.notification.entity.TypeNotification;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByEntrepriseIdOrderByDateEnvoiDesc(Long entrepriseId);

    boolean existsByEntrepriseIdAndTypeAndMessage(Long entrepriseId, TypeNotification type, String message);
}
