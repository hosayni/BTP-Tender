package ma.btptender.entreprise.exception;

public class DocumentEntrepriseNotFoundException extends RuntimeException {

    public DocumentEntrepriseNotFoundException(Long docId, Long entrepriseId) {
        super("Document " + docId + " introuvable pour l'entreprise " + entrepriseId);
    }
}
