package ma.btptender.notification.dto;

import java.time.LocalDateTime;
import ma.btptender.notification.entity.TypeNotification;

public record NotificationResponse(
        Long id,
        Long utilisateurId,
        Long entrepriseId,
        TypeNotification type,
        String message,
        LocalDateTime dateEnvoi,
        boolean lue,
        boolean critique
) {
}
