package ma.btptender.matching.exception;

public class MatchingNotFoundException extends RuntimeException {

    public MatchingNotFoundException(Long matchingId, Long entrepriseId) {
        super("Résultat de matching " + matchingId + " introuvable pour l'entreprise " + entrepriseId);
    }
}
