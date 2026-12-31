package ma.btptender.notification.exception;

public class NotificationNotFoundException extends RuntimeException {

    public NotificationNotFoundException(Long id) {
        super("Notification introuvable avec l'identifiant : " + id);
    }
}
