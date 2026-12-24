package ma.btptender.matching.dto;

import java.time.LocalDateTime;
import java.util.List;
import ma.btptender.matching.entity.SourceExigences;

public record ResultatMatchingResponse(
        Long id,
        Long entrepriseId,
        Long appelOffreId,
        String appelOffreReference,
        double scoreCompatibilite,
        double tauxCouverture,
        boolean scoreProvisoire,
        SourceExigences sourceExigences,
        List<String> criteresSatisfaits,
        List<String> criteresManquants,
        List<String> criteresIndisponibles,
        List<String> avertissements,
        List<CritereEvaluationDto> detailsEvaluation,
        LocalDateTime dateAnalyse
) {
}
