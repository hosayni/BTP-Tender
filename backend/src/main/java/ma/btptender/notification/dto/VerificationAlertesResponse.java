package ma.btptender.notification.dto;

import java.time.LocalDateTime;

public record VerificationAlertesResponse(
        int notificationsCreees,
        LocalDateTime dateVerification
) {
}
