package ma.btptender.matching.service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import ma.btptender.appeloffre.entity.AppelOffre;
import ma.btptender.appeloffre.exception.AppelOffreNotFoundException;
import ma.btptender.appeloffre.repository.AppelOffreRepository;
import ma.btptender.entreprise.entity.DocumentEntreprise;
import ma.btptender.entreprise.entity.Entreprise;
import ma.btptender.entreprise.entity.StatutDocument;
import ma.btptender.entreprise.exception.EntrepriseNotFoundException;
import ma.btptender.entreprise.repository.EntrepriseRepository;
import ma.btptender.matching.dto.CritereEvaluationDto;
import ma.btptender.matching.dto.ExigencesAORequest;
import ma.btptender.matching.dto.ResultatMatchingResponse;
import ma.btptender.matching.dto.StatutCritere;
import ma.btptender.matching.entity.CritereEvaluation;
import ma.btptender.matching.entity.ResultatMatching;
import ma.btptender.matching.entity.SourceExigences;
import ma.btptender.matching.exception.MatchingNotFoundException;
import ma.btptender.matching.repository.ResultatMatchingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MatchingService {

    private static final double POIDS_SECTEUR = 25.0;
    private static final double POIDS_LOCALISATION = 15.0;
    private static final double POIDS_QUALIFICATIONS = 25.0;
    private static final double POIDS_CAPACITE_FINANCIERE = 20.0;
    private static final double POIDS_DOCUMENTS = 15.0;

    private final EntrepriseRepository entrepriseRepository;
    private final AppelOffreRepository appelOffreRepository;
    private final ResultatMatchingRepository resultatMatchingRepository;

    @Transactional
    public ResultatMatchingResponse analyser(
            Long entrepriseId, Long aoId, ExigencesAORequest exigences) {
        Entreprise entreprise = entrepriseRepository.findById(entrepriseId)
                .orElseThrow(() -> new EntrepriseNotFoundException(entrepriseId));
        AppelOffre appelOffre = appelOffreRepository.findById(aoId)
                .orElseThrow(() -> new AppelOffreNotFoundException(aoId));

        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();

        List<CritereEvaluationDto> details = new ArrayList<>();
        List<String> satisfaits = new ArrayList<>();
        List<String> manquants = new ArrayList<>();
        List<String> indisponibles = new ArrayList<>();
        List<String> avertissements = new ArrayList<>();

        details.add(evaluerSecteur(entreprise, appelOffre, satisfaits, manquants));
        details.add(evaluerLocalisation(entreprise, appelOffre, satisfaits, manquants));
        details.add(evaluerQualifications(entreprise, exigences, satisfaits, manquants, indisponibles));
        details.add(evaluerCapaciteFinanciere(entreprise, exigences, satisfaits, manquants, indisponibles));
        details.add(evaluerDocuments(entreprise, exigences, today, satisfaits, manquants, indisponibles));

        if (exigences != null && exigences.cautionProvisoire() != null) {
            String msg = "Caution provisoire (" + exigences.cautionProvisoire()
                    + ") : vérification impossible sans donnée de caution côté entreprise.";
            indisponibles.add(msg);
            details.add(new CritereEvaluationDto(
                    "Caution provisoire", StatutCritere.INDISPONIBLE, 0.0, 0.0, msg));
        }

        if (appelOffre.getDateLimite() != null && appelOffre.getDateLimite().isBefore(now)) {
            avertissements.add("La date limite de dépôt de l'appel d'offres ("
                    + appelOffre.getDateLimite() + ") est dépassée.");
        }

        double scoreTotal = round2(details.stream()
                .mapToDouble(CritereEvaluationDto::pointsObtenus)
                .sum());

        double tauxCouverture = round2(details.stream()
                .filter(c -> c.statut() != StatutCritere.INDISPONIBLE)
                .mapToDouble(CritereEvaluationDto::poidsMax)
                .sum());

        boolean scoreProvisoire = !indisponibles.isEmpty();
        SourceExigences source = determinerSource(exigences);

        List<CritereEvaluation> persistedDetails = details.stream()
                .map(d -> CritereEvaluation.builder()
                        .nomCritere(d.nomCritere())
                        .statut(d.statut())
                        .poidsMax(d.poidsMax())
                        .pointsObtenus(d.pointsObtenus())
                        .detail(d.detail())
                        .build())
                .toList();

        ResultatMatching entity = ResultatMatching.builder()
                .entreprise(entreprise)
                .appelOffre(appelOffre)
                .scoreCompatibilite(scoreTotal)
                .tauxCouverture(tauxCouverture)
                .scoreProvisoire(scoreProvisoire)
                .sourceExigences(source)
                .criteresSatisfaits(satisfaits)
                .criteresManquants(manquants)
                .criteresIndisponibles(indisponibles)
                .avertissements(avertissements)
                .detailsEvaluation(persistedDetails)
                .dateAnalyse(now)
                .build();

        ResultatMatching saved = resultatMatchingRepository.save(entity);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ResultatMatchingResponse> listByEntreprise(Long entrepriseId) {
        if (!entrepriseRepository.existsById(entrepriseId)) {
            throw new EntrepriseNotFoundException(entrepriseId);
        }
        return resultatMatchingRepository.findByEntrepriseIdOrderByDateAnalyseDesc(entrepriseId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ResultatMatchingResponse getByIdAndEntreprise(Long matchingId, Long entrepriseId) {
        ResultatMatching resultat = resultatMatchingRepository.findByIdAndEntrepriseId(matchingId, entrepriseId)
                .orElseThrow(() -> new MatchingNotFoundException(matchingId, entrepriseId));
        return toResponse(resultat);
    }

    private CritereEvaluationDto evaluerSecteur(
            Entreprise entreprise,
            AppelOffre ao,
            List<String> satisfaits,
            List<String> manquants) {
        String entSecteur = normalize(entreprise.getSecteurActivite());
        String aoSecteur = normalize(ao.getSecteur());

        boolean match = !entSecteur.isEmpty()
                && !aoSecteur.isEmpty()
                && (entSecteur.equals(aoSecteur) || entSecteur.contains(aoSecteur) || aoSecteur.contains(entSecteur));

        if (match) {
            String msg = "Secteur compatible : " + entreprise.getSecteurActivite() + " / " + ao.getSecteur();
            satisfaits.add(msg);
            return new CritereEvaluationDto("Secteur", StatutCritere.SATISFAIT, POIDS_SECTEUR, POIDS_SECTEUR, msg);
        }
        String msg = "Secteur différent : entreprise '" + entreprise.getSecteurActivite()
                + "' vs AO '" + ao.getSecteur() + "'";
        manquants.add(msg);
        return new CritereEvaluationDto("Secteur", StatutCritere.NON_SATISFAIT, POIDS_SECTEUR, 0.0, msg);
    }

    private CritereEvaluationDto evaluerLocalisation(
            Entreprise entreprise,
            AppelOffre ao,
            List<String> satisfaits,
            List<String> manquants) {
        String entLoc = normalize(entreprise.getLocalisation());
        String aoLoc = normalize(ao.getLocalisation());

        boolean match = !entLoc.isEmpty()
                && !aoLoc.isEmpty()
                && (entLoc.equals(aoLoc) || entLoc.contains(aoLoc) || aoLoc.contains(entLoc));

        if (match) {
            String msg = "Localisation compatible : " + ao.getLocalisation();
            satisfaits.add(msg);
            return new CritereEvaluationDto(
                    "Localisation", StatutCritere.SATISFAIT, POIDS_LOCALISATION, POIDS_LOCALISATION, msg);
        }
        String msg = "Localisation différente : entreprise '" + entreprise.getLocalisation()
                + "' vs AO '" + ao.getLocalisation() + "'";
        manquants.add(msg);
        return new CritereEvaluationDto("Localisation", StatutCritere.NON_SATISFAIT, POIDS_LOCALISATION, 0.0, msg);
    }

    private CritereEvaluationDto evaluerQualifications(
            Entreprise entreprise,
            ExigencesAORequest exigences,
            List<String> satisfaits,
            List<String> manquants,
            List<String> indisponibles) {
        List<String> requises = exigences != null && exigences.qualificationsRequises() != null
                ? exigences.qualificationsRequises().stream().filter(q -> q != null && !q.isBlank()).toList()
                : List.of();

        if (requises.isEmpty()) {
            String msg = "Qualifications requises indisponibles (non extraites de l'AO).";
            indisponibles.add(msg);
            return new CritereEvaluationDto(
                    "Qualifications", StatutCritere.INDISPONIBLE, POIDS_QUALIFICATIONS, 0.0, msg);
        }

        Set<String> entQuals = entreprise.getQualifications() == null
                ? Set.of()
                : entreprise.getQualifications().stream().map(this::normalize).collect(Collectors.toSet());

        List<String> couvertes = new ArrayList<>();
        List<String> nonCouvertes = new ArrayList<>();

        for (String req : requises) {
            String reqNorm = normalize(req);
            boolean hasQual = entQuals.stream().anyMatch(eq -> eq.equals(reqNorm) || eq.contains(reqNorm));
            if (hasQual) {
                couvertes.add(req);
            } else {
                nonCouvertes.add(req);
            }
        }

        double points = round2(POIDS_QUALIFICATIONS * ((double) couvertes.size() / requises.size()));

        if (nonCouvertes.isEmpty()) {
            String msg = "Toutes les qualifications requises sont couvertes (" + couvertes.size() + "/" + requises.size() + ").";
            satisfaits.add(msg);
            return new CritereEvaluationDto(
                    "Qualifications", StatutCritere.SATISFAIT, POIDS_QUALIFICATIONS, points, msg);
        }

        String msg = "Qualifications manquantes (" + couvertes.size() + "/" + requises.size() + ") : "
                + String.join(", ", nonCouvertes);
        manquants.add(msg);
        return new CritereEvaluationDto(
                "Qualifications", StatutCritere.NON_SATISFAIT, POIDS_QUALIFICATIONS, points, msg);
    }

    private CritereEvaluationDto evaluerCapaciteFinanciere(
            Entreprise entreprise,
            ExigencesAORequest exigences,
            List<String> satisfaits,
            List<String> manquants,
            List<String> indisponibles) {
        BigDecimal minRequis = exigences != null ? exigences.capaciteFinanciereMin() : null;
        BigDecimal capaciteEnt = entreprise.getCapaciteFinanciere();

        if (minRequis == null) {
            String msg = "Capacité financière minimale requise indisponible sur l'AO.";
            indisponibles.add(msg);
            return new CritereEvaluationDto(
                    "Capacité financière", StatutCritere.INDISPONIBLE, POIDS_CAPACITE_FINANCIERE, 0.0, msg);
        }

        if (capaciteEnt == null) {
            String msg = "Capacité financière de l'entreprise non renseignée.";
            indisponibles.add(msg);
            return new CritereEvaluationDto(
                    "Capacité financière", StatutCritere.INDISPONIBLE, POIDS_CAPACITE_FINANCIERE, 0.0, msg);
        }

        if (capaciteEnt.compareTo(minRequis) >= 0) {
            String msg = "Capacité financière suffisante (" + capaciteEnt + " >= " + minRequis + ").";
            satisfaits.add(msg);
            return new CritereEvaluationDto(
                    "Capacité financière", StatutCritere.SATISFAIT, POIDS_CAPACITE_FINANCIERE, POIDS_CAPACITE_FINANCIERE, msg);
        }

        String msg = "Capacité financière insuffisante (" + capaciteEnt + " < " + minRequis + ").";
        manquants.add(msg);
        return new CritereEvaluationDto(
                "Capacité financière", StatutCritere.NON_SATISFAIT, POIDS_CAPACITE_FINANCIERE, 0.0, msg);
    }

    private CritereEvaluationDto evaluerDocuments(
            Entreprise entreprise,
            ExigencesAORequest exigences,
            LocalDate today,
            List<String> satisfaits,
            List<String> manquants,
            List<String> indisponibles) {
        List<String> piecesExigees = exigences != null && exigences.piecesExigees() != null
                ? exigences.piecesExigees().stream().filter(p -> p != null && !p.isBlank()).toList()
                : List.of();

        if (piecesExigees.isEmpty()) {
            String msg = "Liste des pièces administratives exigées indisponible sur l'AO.";
            indisponibles.add(msg);
            return new CritereEvaluationDto(
                    "Documents administratifs", StatutCritere.INDISPONIBLE, POIDS_DOCUMENTS, 0.0, msg);
        }

        List<DocumentEntreprise> docs = entreprise.getDocuments() != null ? entreprise.getDocuments() : List.of();
        List<String> valides = new ArrayList<>();
        List<String> nonValides = new ArrayList<>();

        for (String piece : piecesExigees) {
            String pieceNorm = normalize(piece);
            List<DocumentEntreprise> correspondants = docs.stream()
                    .filter(d -> normalize(d.getTypeDocument()).equals(pieceNorm))
                    .toList();

            boolean hasValidDoc = correspondants.stream()
                    .anyMatch(d -> d.getStatut() == StatutDocument.VALIDE && !d.estExpire(today));

            if (hasValidDoc) {
                valides.add(piece);
            } else {
                boolean hasExpiredDespiteStatus = correspondants.stream()
                        .anyMatch(d -> d.getStatut() == StatutDocument.VALIDE && d.estExpire(today));
                if (hasExpiredDespiteStatus) {
                    nonValides.add(piece + " (expiré)");
                } else {
                    nonValides.add(piece + " (manquant ou non valide)");
                }
            }
        }

        double points = round2(POIDS_DOCUMENTS * ((double) valides.size() / piecesExigees.size()));

        if (nonValides.isEmpty()) {
            String msg = "Toutes les pièces exigées sont valides et non expirées ("
                    + valides.size() + "/" + piecesExigees.size() + ").";
            satisfaits.add(msg);
            return new CritereEvaluationDto(
                    "Documents administratifs", StatutCritere.SATISFAIT, POIDS_DOCUMENTS, points, msg);
        }

        String msg = "Pièces manquantes ou expirées (" + valides.size() + "/" + piecesExigees.size() + ") : "
                + String.join(", ", nonValides);
        manquants.add(msg);
        return new CritereEvaluationDto(
                "Documents administratifs", StatutCritere.NON_SATISFAIT, POIDS_DOCUMENTS, points, msg);
    }

    private SourceExigences determinerSource(ExigencesAORequest exigences) {
        if (exigences == null) {
            return SourceExigences.AUCUNE;
        }
        boolean hasQuals = exigences.qualificationsRequises() != null
                && exigences.qualificationsRequises().stream().anyMatch(q -> q != null && !q.isBlank());
        boolean hasPieces = exigences.piecesExigees() != null
                && exigences.piecesExigees().stream().anyMatch(p -> p != null && !p.isBlank());
        boolean hasFinance = exigences.capaciteFinanciereMin() != null || exigences.cautionProvisoire() != null;

        return (hasQuals || hasPieces || hasFinance) ? SourceExigences.SAISIE_MANUELLE : SourceExigences.AUCUNE;
    }

    private String normalize(String input) {
        if (input == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(input, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim()
                .replaceAll("\\s+", " ");
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private ResultatMatchingResponse toResponse(ResultatMatching entity) {
        List<CritereEvaluationDto> details = entity.getDetailsEvaluation() == null
                ? List.of()
                : entity.getDetailsEvaluation().stream()
                        .map(d -> new CritereEvaluationDto(
                                d.getNomCritere(),
                                d.getStatut(),
                                d.getPoidsMax(),
                                d.getPointsObtenus(),
                                d.getDetail()))
                        .toList();

        return new ResultatMatchingResponse(
                entity.getId(),
                entity.getEntreprise().getId(),
                entity.getAppelOffre().getId(),
                entity.getAppelOffre().getReference(),
                entity.getScoreCompatibilite(),
                entity.getTauxCouverture(),
                entity.isScoreProvisoire(),
                entity.getSourceExigences(),
                List.copyOf(entity.getCriteresSatisfaits()),
                List.copyOf(entity.getCriteresManquants()),
                List.copyOf(entity.getCriteresIndisponibles()),
                List.copyOf(entity.getAvertissements()),
                details,
                entity.getDateAnalyse());
    }
}
