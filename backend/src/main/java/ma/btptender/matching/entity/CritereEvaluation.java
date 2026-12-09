package ma.btptender.matching.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ma.btptender.matching.dto.StatutCritere;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CritereEvaluation {

    @Column(name = "nom_critere", nullable = false)
    private String nomCritere;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutCritere statut;

    @Column(name = "poids_max", nullable = false)
    private double poidsMax;

    @Column(name = "points_obtenus", nullable = false)
    private double pointsObtenus;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String detail;
}
