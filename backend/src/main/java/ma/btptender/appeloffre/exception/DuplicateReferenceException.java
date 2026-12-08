package ma.btptender.appeloffre.exception;

public class DuplicateReferenceException extends RuntimeException {

    public DuplicateReferenceException(String reference) {
        super("Un appel d'offres avec la référence '" + reference + "' existe déjà");
    }
}
