package ma.btptender.appeloffre.dto;

public record DocumentAODto(
        Long id,
        String nomFichier,
        String type,
        boolean estScanne,
        String texteExtrait
) {
}
