package ma.btptender.entreprise.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import ma.btptender.entreprise.dto.EntrepriseRequest;
import ma.btptender.entreprise.dto.EntrepriseResponse;
import ma.btptender.entreprise.entity.Entreprise;
import ma.btptender.entreprise.entity.StatutDocument;
import ma.btptender.entreprise.exception.EntrepriseNotFoundException;
import ma.btptender.entreprise.repository.DocumentEntrepriseRepository;
import ma.btptender.entreprise.repository.EntrepriseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EntrepriseService {

    private final EntrepriseRepository entrepriseRepository;
    private final DocumentEntrepriseRepository documentEntrepriseRepository;
    private final DatabaseTenantUserLookup tenantUserLookup;

    @Transactional(readOnly = true)
    public List<EntrepriseResponse> listAccessible(String keycloakId, boolean isPlatformAdmin) {
        if (isPlatformAdmin) {
            return entrepriseRepository.findAll().stream()
                    .map(this::toResponse)
                    .toList();
        }
        return tenantUserLookup.findEntrepriseIdByKeycloakId(keycloakId)
                .flatMap(entrepriseRepository::findById)
                .map(this::toResponse)
                .map(List::of)
                .orElseGet(List::of);
    }

    @Transactional(readOnly = true)
    public EntrepriseResponse getById(Long id) {
        Entreprise entreprise = entrepriseRepository.findById(id)
                .orElseThrow(() -> new EntrepriseNotFoundException(id));
        return toResponse(entreprise);
    }

    @Transactional
    public EntrepriseResponse create(EntrepriseRequest request) {
        Entreprise entreprise = Entreprise.builder()
                .raisonSociale(request.raisonSociale().trim())
                .secteurActivite(request.secteurActivite().trim())
                .localisation(request.localisation().trim())
                .qualifications(normalizeQualifications(request.qualifications()))
                .capaciteFinanciere(request.capaciteFinanciere())
                .build();
        return toResponse(entrepriseRepository.save(entreprise));
    }

    @Transactional
    public EntrepriseResponse update(Long id, EntrepriseRequest request) {
        Entreprise entreprise = entrepriseRepository.findById(id)
                .orElseThrow(() -> new EntrepriseNotFoundException(id));

        entreprise.setRaisonSociale(request.raisonSociale().trim());
        entreprise.setSecteurActivite(request.secteurActivite().trim());
        entreprise.setLocalisation(request.localisation().trim());
        entreprise.setQualifications(normalizeQualifications(request.qualifications()));
        entreprise.setCapaciteFinanciere(request.capaciteFinanciere());

        return toResponse(entrepriseRepository.save(entreprise));
    }

    private List<String> normalizeQualifications(List<String> qualifications) {
        if (qualifications == null) {
            return new ArrayList<>();
        }
        return new ArrayList<>(qualifications.stream()
                .filter(q -> q != null && !q.isBlank())
                .map(String::trim)
                .distinct()
                .toList());
    }

    private EntrepriseResponse toResponse(Entreprise entreprise) {
        int valides = entreprise.getId() != null
                ? (int) documentEntrepriseRepository.countValidDocuments(
                        entreprise.getId(), StatutDocument.VALIDE, LocalDate.now())
                : 0;
        List<String> quals = entreprise.getQualifications() != null
                ? List.copyOf(entreprise.getQualifications())
                : List.of();
        return new EntrepriseResponse(
                entreprise.getId(),
                entreprise.getRaisonSociale(),
                entreprise.getSecteurActivite(),
                entreprise.getLocalisation(),
                quals,
                entreprise.getCapaciteFinanciere(),
                valides);
    }
}
