package ma.btptender.checklist.exception;

public class ChecklistItemNotFoundException extends RuntimeException {

    public ChecklistItemNotFoundException(Long checklistId, Long itemId) {
        super("Pièce introuvable (id=" + itemId + ") dans la checklist " + checklistId);
    }
}
