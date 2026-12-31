package ma.btptender.checklist.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import ma.btptender.appeloffre.exception.AppelOffreNotFoundException;
import ma.btptender.appeloffre.repository.AppelOffreRepository;
import ma.btptender.checklist.dto.ChecklistDossierResponse;
import ma.btptender.checklist.dto.ChecklistItemDto;
import ma.btptender.checklist.entity.ChecklistDossier;
import ma.btptender.checklist.entity.ChecklistItem;
import ma.btptender.checklist.entity.StatutDossier;
import ma.btptender.checklist.entity.StatutItemChecklist;
import ma.btptender.checklist.exception.ChecklistItemNotFoundException;
import ma.btptender.checklist.exception.ChecklistNotFoundException;
import ma.btptender.checklist.repository.ChecklistDossierRepository;
import ma.btptender.entreprise.entity.DocumentEntreprise;
import ma.btptender.entreprise.entity.StatutDocument;
import ma.btptender.entreprise.exception.EntrepriseNotFoundException;
import ma.btptender.entreprise.repository.DocumentEntrepriseRepository;
import ma.btptender.entreprise.repository.EntrepriseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ChecklistService {

    private static final List<String> DEFAULT_PIECES_BTP = List.of(
            "Attestation fiscale",
            "Attestation CNSS",
            "Caution provisoire",
            "Dossier administratif",
            "Dossier technique");

    private final ChecklistDossierRepository checklistDossierRepository;
    private final DocumentEntrepriseRepository documentEntrepriseRepository;
    private final EntrepriseRepository entrepriseRepository;
    private final AppelOffreRepository appelOffreRepository;

    @Transactional
    public ChecklistDossierResponse genererChecklist(
            Long entrepriseId, Long appelOffreId, List<String> piecesExigees) {
        if (!entrepriseRepository.existsById(entrepriseId)) {
            throw new EntrepriseNotFoundException(entrepriseId);
        }
        if (!appelOffreRepository.existsById(appelOffreId)) {
            throw new AppelOffreNotFoundException(appelOffreId);
        }

        List<String> pieces = normalizePieces(piecesExigees);
        List<DocumentEntreprise> documents = documentEntrepriseRepository.findByEntrepriseId(entrepriseId);
        LocalDate today = LocalDate.now();

        ChecklistDossier checklist = ChecklistDossier.builder()
                .entrepriseId(entrepriseId)
                .appelOffreId(appelOffreId)
                .dateCreation(LocalDateTime.now())
                .tauxAvancement(0)
                .statutDossier(StatutDossier.INCOMPLET)
                .build();

        for (String piece : pieces) {
            Optional<DocumentEntreprise> matchingDoc = findMatchingDocument(documents, piece);
            StatutItemChecklist statut;
            Long documentId = null;

            if (matchingDoc.isEmpty()) {
                statut = StatutItemChecklist.MANQUANTE;
            } else {
                DocumentEntreprise doc = matchingDoc.get();
                documentId = doc.getId();
                if (doc.estExpire(today) || doc.getStatut() == StatutDocument.EXPIRE) {
                    statut = StatutItemChecklist.EXPIREE;
                } else {
                    statut = StatutItemChecklist.DISPONIBLE;
                }
            }

            checklist.addItem(ChecklistItem.builder()
                    .nomPiece(piece)
                    .statut(statut)
                    .documentEntrepriseId(documentId)
                    .build());
        }

        checklist.recalculerAvancement();
        ChecklistDossier saved = checklistDossierRepository.save(checklist);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ChecklistDossierResponse> listerParEntreprise(Long entrepriseId) {
        return checklistDossierRepository.findByEntrepriseIdOrderByDateCreationDesc(entrepriseId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ChecklistDossierResponse getById(Long checklistId) {
        ChecklistDossier checklist = checklistDossierRepository.findById(checklistId)
                .orElseThrow(() -> new ChecklistNotFoundException(checklistId));
        return toResponse(checklist);
    }

    @Transactional
    public ChecklistDossierResponse marquerPiecePrete(Long checklistId, Long itemId) {
        ChecklistDossier checklist = checklistDossierRepository.findById(checklistId)
                .orElseThrow(() -> new ChecklistNotFoundException(checklistId));

        ChecklistItem item = checklist.getItems().stream()
                .filter(candidate -> itemId.equals(candidate.getId()))
                .findFirst()
                .orElseThrow(() -> new ChecklistItemNotFoundException(checklistId, itemId));

        item.setStatut(StatutItemChecklist.PRETE);
        checklist.recalculerAvancement();

        ChecklistDossier saved = checklistDossierRepository.save(checklist);
        return toResponse(saved);
    }

    private List<String> normalizePieces(List<String> piecesExigees) {
        List<String> source = (piecesExigees == null || piecesExigees.isEmpty())
                ? DEFAULT_PIECES_BTP
                : piecesExigees;

        Map<String, String> unique = new LinkedHashMap<>();
        for (String piece : source) {
            if (piece != null && !piece.isBlank()) {
                String trimmed = piece.trim();
                unique.putIfAbsent(normalizeText(trimmed), trimmed);
            }
        }
        return unique.isEmpty() ? DEFAULT_PIECES_BTP : List.copyOf(unique.values());
    }

    private Optional<DocumentEntreprise> findMatchingDocument(List<DocumentEntreprise> documents, String nomPiece) {
        if (documents == null || documents.isEmpty()) {
            return Optional.empty();
        }
        String target = normalizeText(nomPiece);

        Optional<DocumentEntreprise> exact = documents.stream()
                .filter(doc -> doc.getTypeDocument() != null && normalizeText(doc.getTypeDocument()).equals(target))
                .findFirst();
        if (exact.isPresent()) {
            return exact;
        }

        return documents.stream()
                .filter(doc -> {
                    if (doc.getTypeDocument() == null) {
                        return false;
                    }
                    String docType = normalizeText(doc.getTypeDocument());
                    return !docType.isEmpty() && (target.contains(docType) || docType.contains(target));
                })
                .findFirst();
    }

    private String normalizeText(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private ChecklistDossierResponse toResponse(ChecklistDossier checklist) {
        List<ChecklistItemDto> itemDtos = checklist.getItems() == null
                ? List.of()
                : checklist.getItems().stream()
                        .map(item -> new ChecklistItemDto(
                                item.getId(),
                                item.getNomPiece(),
                                item.getStatut(),
                                item.getDocumentEntrepriseId()))
                        .toList();

        return new ChecklistDossierResponse(
                checklist.getId(),
                checklist.getEntrepriseId(),
                checklist.getAppelOffreId(),
                checklist.getDateCreation(),
                checklist.getTauxAvancement(),
                checklist.getStatutDossier(),
                itemDtos);
    }
}
