package ma.btptender.matching.dto;

public record CritereEvaluationDto(
        String nomCritere,
        StatutCritere statut,
        double poidsMax,
        double pointsObtenus,
        String detail
) {
}
