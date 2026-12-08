package ma.btptender.appeloffre.exception;

public class AppelOffreNotFoundException extends RuntimeException {

    public AppelOffreNotFoundException(Long id) {
        super("Appel d'offres introuvable avec l'identifiant : " + id);
    }
}
