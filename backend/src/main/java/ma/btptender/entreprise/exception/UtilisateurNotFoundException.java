package ma.btptender.entreprise.exception;

public class UtilisateurNotFoundException extends RuntimeException {

    public UtilisateurNotFoundException(Long userId, Long entrepriseId) {
        super("Utilisateur " + userId + " introuvable pour l'entreprise " + entrepriseId);
    }
}
