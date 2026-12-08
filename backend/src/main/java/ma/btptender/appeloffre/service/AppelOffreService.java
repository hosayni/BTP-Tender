package ma.btptender.appeloffre.service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import ma.btptender.appeloffre.dto.AppelOffreResponse;
import ma.btptender.appeloffre.dto.CreateAppelOffreRequest;
import ma.btptender.appeloffre.dto.CreateDocumentRequest;
import ma.btptender.appeloffre.dto.DocumentAODto;
import ma.btptender.appeloffre.dto.DocumentUploadedEvent;
import ma.btptender.appeloffre.entity.AppelOffre;
import ma.btptender.appeloffre.entity.DocumentAO;
import ma.btptender.appeloffre.exception.AppelOffreNotFoundException;
import ma.btptender.appeloffre.exception.DuplicateReferenceException;
import ma.btptender.appeloffre.messaging.AppelOffreEventPublisher;
import ma.btptender.appeloffre.repository.AppelOffreRepository;
import ma.btptender.appeloffre.repository.AppelOffreSpecifications;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AppelOffreService {

    private final AppelOffreRepository appelOffreRepository;
    private final AppelOffreEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public List<AppelOffreResponse> search(
            String secteur, String localisation, String motCle, Boolean ouvertUniquement) {
        LocalDateTime now = LocalDateTime.now();
        Specification<AppelOffre> spec = AppelOffreSpecifications.withFilters(
                secteur, localisation, motCle, ouvertUniquement, now);

        return appelOffreRepository.findAll(spec, Sort.by(Sort.Direction.ASC, "dateLimite")).stream()
                .map(ao -> toResponse(ao, now))
                .toList();
    }

    @Transactional(readOnly = true)
    public AppelOffreResponse getById(Long id) {
        AppelOffre appelOffre = appelOffreRepository.findById(id)
                .orElseThrow(() -> new AppelOffreNotFoundException(id));
        return toResponse(appelOffre, LocalDateTime.now());
    }

    @Transactional
    public AppelOffreResponse importAppelOffre(CreateAppelOffreRequest request) {
        if (appelOffreRepository.existsByReference(request.reference())) {
            throw new DuplicateReferenceException(request.reference());
        }

        AppelOffre appelOffre = AppelOffre.builder()
                .reference(request.reference())
                .objet(request.objet())
                .organisme(request.organisme())
                .secteur(request.secteur())
                .localisation(request.localisation())
                .dateLimite(request.dateLimite())
                .build();

        List<CreateDocumentRequest> docRequests =
                request.documents() != null ? request.documents() : Collections.emptyList();
        for (CreateDocumentRequest docReq : docRequests) {
            DocumentAO document = DocumentAO.builder()
                    .nomFichier(docReq.nomFichier())
                    .type(docReq.type())
                    .estScanne(docReq.estScanne())
                    .texteExtrait(docReq.texteExtrait())
                    .build();
            appelOffre.addDocument(document);
        }

        AppelOffre saved = appelOffreRepository.save(appelOffre);
        LocalDateTime now = LocalDateTime.now();

        if (saved.getDocuments().isEmpty()) {
            eventPublisher.publishDocumentUploaded(new DocumentUploadedEvent(
                    saved.getId(),
                    saved.getReference(),
                    null,
                    null,
                    null,
                    false,
                    now));
        } else {
            for (DocumentAO document : saved.getDocuments()) {
                publishEventForDocument(saved, document, now);
            }
        }

        return toResponse(saved, now);
    }

    @Transactional
    public AppelOffreResponse addDocument(Long appelOffreId, CreateDocumentRequest request) {
        AppelOffre appelOffre = appelOffreRepository.findById(appelOffreId)
                .orElseThrow(() -> new AppelOffreNotFoundException(appelOffreId));

        DocumentAO document = DocumentAO.builder()
                .nomFichier(request.nomFichier())
                .type(request.type())
                .estScanne(request.estScanne())
                .texteExtrait(request.texteExtrait())
                .build();
        appelOffre.addDocument(document);

        AppelOffre saved = appelOffreRepository.save(appelOffre);
        DocumentAO persistedDoc = saved.getDocuments().get(saved.getDocuments().size() - 1);
        LocalDateTime now = LocalDateTime.now();

        publishEventForDocument(saved, persistedDoc, now);

        return toResponse(saved, now);
    }

    private void publishEventForDocument(AppelOffre appelOffre, DocumentAO document, LocalDateTime timestamp) {
        eventPublisher.publishDocumentUploaded(new DocumentUploadedEvent(
                appelOffre.getId(),
                appelOffre.getReference(),
                document.getId(),
                document.getNomFichier(),
                document.getType(),
                document.isEstScanne(),
                timestamp));
    }

    private AppelOffreResponse toResponse(AppelOffre appelOffre, LocalDateTime now) {
        List<DocumentAODto> documentDtos = appelOffre.getDocuments() == null
                ? Collections.emptyList()
                : appelOffre.getDocuments().stream()
                        .map(doc -> new DocumentAODto(
                                doc.getId(),
                                doc.getNomFichier(),
                                doc.getType(),
                                doc.isEstScanne(),
                                doc.getTexteExtrait()))
                        .toList();

        boolean ouvert = appelOffre.getDateLimite() != null && appelOffre.getDateLimite().isAfter(now);

        return new AppelOffreResponse(
                appelOffre.getId(),
                appelOffre.getReference(),
                appelOffre.getObjet(),
                appelOffre.getOrganisme(),
                appelOffre.getSecteur(),
                appelOffre.getLocalisation(),
                appelOffre.getDateLimite(),
                ouvert,
                documentDtos);
    }
}
