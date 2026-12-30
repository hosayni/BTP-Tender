package ma.btptender.appeloffre.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AnalysisCompletedEvent(
        String status,
        @JsonProperty("appel_offre_id") @JsonAlias("appelOffreId") Long appelOffreId,
        @JsonProperty("document_id") @JsonAlias("documentId") Long documentId,
        @JsonProperty("texte_extrait") @JsonAlias("texteExtrait") String texteExtrait,
        @JsonProperty("est_scanne") @JsonAlias("estScanne") boolean estScanne,
        @JsonProperty("exigences_techniques") @JsonAlias("exigencesTechniques") List<String> exigencesTechniques,
        @JsonProperty("qualifications_requises") @JsonAlias("qualifications") List<String> qualifications,
        @JsonProperty("pieces_administratives") @JsonAlias("piecesExigees") List<String> piecesExigees,
        @JsonProperty("date_limite_depot") @JsonAlias("dateLimite") String dateLimite
) {
}
