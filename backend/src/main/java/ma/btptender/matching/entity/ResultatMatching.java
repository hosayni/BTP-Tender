package ma.btptender.matching.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ma.btptender.appeloffre.entity.AppelOffre;
import ma.btptender.entreprise.entity.Entreprise;

@Entity
@Table(name = "resultats_matching")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResultatMatching {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "entreprise_id", nullable = false)
    private Entreprise entreprise;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appel_offre_id", nullable = false)
    private AppelOffre appelOffre;

    @Column(name = "score_compatibilite", nullable = false)
    private Double scoreCompatibilite;

    @Column(name = "taux_couverture", nullable = false)
    private Double tauxCouverture;

    @Column(name = "score_provisoire", nullable = false)
    private boolean scoreProvisoire;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_exigences", nullable = false)
    private SourceExigences sourceExigences;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "matching_criteres_satisfaits", joinColumns = @JoinColumn(name = "matching_id"))
    @Column(name = "critere", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<String> criteresSatisfaits = new ArrayList<>();

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "matching_criteres_manquants", joinColumns = @JoinColumn(name = "matching_id"))
    @Column(name = "critere", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<String> criteresManquants = new ArrayList<>();

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "matching_criteres_indisponibles", joinColumns = @JoinColumn(name = "matching_id"))
    @Column(name = "critere", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<String> criteresIndisponibles = new ArrayList<>();

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "matching_avertissements", joinColumns = @JoinColumn(name = "matching_id"))
    @Column(name = "avertissement", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<String> avertissements = new ArrayList<>();

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "matching_details_evaluation", joinColumns = @JoinColumn(name = "matching_id"))
    @OrderColumn(name = "ordre")
    @Builder.Default
    private List<CritereEvaluation> detailsEvaluation = new ArrayList<>();

    @Column(name = "date_analyse", nullable = false)
    private LocalDateTime dateAnalyse;
}
