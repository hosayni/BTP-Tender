package ma.btptender.entreprise.service;

import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import ma.btptender.entreprise.dto.DocumentEntrepriseRequest;
import ma.btptender.entreprise.dto.DocumentEntrepriseResponse;
import ma.btptender.entreprise.dto.RenouvelerDocumentRequest;
import ma.btptender.entreprise.entity.DocumentEntreprise;
import ma.btptender.entreprise.entity.Entreprise;
import ma.btptender.entreprise.entity.StatutDocument;
import ma.btptender.entreprise.exception.DocumentEntrepriseNotFoundException;
import ma.btptender.entreprise.exception.EntrepriseNotFoundException;
import ma.btptender.entreprise.repository.DocumentEntrepriseRepository;
import ma.btptender.entreprise.repository.EntrepriseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DocumentEntrepriseService {

    private final EntrepriseRepository entrepriseRepository;
    private final DocumentEntrepriseRepository documentEntrepriseRepository;

    @Transactional(readOnly = true)
    public List<DocumentEntrepriseResponse> listByEntreprise(Long entrepriseId, boolean validesUniquement) {
        Entreprise entreprise = entrepriseRepository.findById(entrepriseId)
                .orElseThrow(() -> new EntrepriseNotFoundException(entrepriseId));

        LocalDate today = LocalDate.now();
        List<DocumentEntreprise> docs = validesUniquement
                ? entreprise.getDocumentsValides(today)
                : documentEntrepriseRepository.findByEntrepriseId(entrepriseId);

        return docs.stream()
                .map(doc -> toResponse(doc, today))
                .toList();
    }

    @Transactional
    public DocumentEntrepriseResponse addDocument(Long entrepriseId, DocumentEntrepriseRequest request) {
        Entreprise entreprise = entrepriseRepository.findById(entrepriseId)
                .orElseThrow(() -> new EntrepriseNotFoundException(entrepriseId));

        StatutDocument statut = request.statut() != null ? request.statut() : StatutDocument.VALIDE;

        DocumentEntreprise document = DocumentEntreprise.builder()
                .typeDocument(request.typeDocument().trim())
                .fichierUrl(request.fichierUrl().trim())
                .dateExpiration(request.dateExpiration())
                .statut(statut)
                .entreprise(entreprise)
                .build();

        DocumentEntreprise saved = documentEntrepriseRepository.save(document);
        return toResponse(saved, LocalDate.now());
    }

    @Transactional
    public DocumentEntrepriseResponse renouveler(
            Long entrepriseId, Long docId, RenouvelerDocumentRequest request) {
        DocumentEntreprise document = documentEntrepriseRepository.findByIdAndEntrepriseId(docId, entrepriseId)
                .orElseThrow(() -> new DocumentEntrepriseNotFoundException(docId, entrepriseId));

        document.renouveler(request.nouvelleUrl(), request.nouvelleDateExpiration());
        DocumentEntreprise saved = documentEntrepriseRepository.save(document);
        return toResponse(saved, LocalDate.now());
    }

    @Transactional
    public void delete(Long entrepriseId, Long docId) {
        DocumentEntreprise document = documentEntrepriseRepository.findByIdAndEntrepriseId(docId, entrepriseId)
                .orElseThrow(() -> new DocumentEntrepriseNotFoundException(docId, entrepriseId));
        documentEntrepriseRepository.delete(document);
    }

    private DocumentEntrepriseResponse toResponse(DocumentEntreprise doc, LocalDate today) {
        return new DocumentEntrepriseResponse(
                doc.getId(),
                doc.getEntreprise().getId(),
                doc.getTypeDocument(),
                doc.getFichierUrl(),
                doc.getDateExpiration(),
                doc.getStatut(),
                doc.estExpire(today));
    }
}
