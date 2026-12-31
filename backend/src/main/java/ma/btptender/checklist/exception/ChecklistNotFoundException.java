package ma.btptender.checklist.exception;

public class ChecklistNotFoundException extends RuntimeException {

    public ChecklistNotFoundException(Long id) {
        super("Checklist introuvable avec l'identifiant : " + id);
    }
}
