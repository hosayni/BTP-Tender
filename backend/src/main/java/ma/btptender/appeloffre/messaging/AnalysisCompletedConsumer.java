package ma.btptender.appeloffre.messaging;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ma.btptender.appeloffre.dto.AnalysisCompletedEvent;
import ma.btptender.appeloffre.repository.DocumentAORepository;
import ma.btptender.config.RabbitMQConfig;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class AnalysisCompletedConsumer {

    private final DocumentAORepository documentRepository;

    @Transactional
    @RabbitListener(queues = RabbitMQConfig.AO_ANALYSIS_COMPLETED_QUEUE)
    public void consume(AnalysisCompletedEvent event) {
        if (event.documentId() == null || (event.status() != null && !"COMPLETED".equals(event.status()))) {
            log.warn("Analyse ignorée (documentId={}, status={})", event.documentId(), event.status());
            return;
        }
        documentRepository.findById(event.documentId()).ifPresentOrElse(document -> {
            if (event.appelOffreId() != null && !event.appelOffreId().equals(document.getAppelOffre().getId())) {
                log.warn("Analyse ignorée pour le document {} : appel d'offres différent", event.documentId());
                return;
            }
            document.setTexteExtrait(event.texteExtrait());
            document.setEstScanne(event.estScanne());
            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("exigences_techniques", event.exigencesTechniques() == null ? List.of() : event.exigencesTechniques());
            summary.put("qualifications_requises", event.qualifications() == null ? List.of() : event.qualifications());
            summary.put("pieces_administratives", event.piecesExigees() == null ? List.of() : event.piecesExigees());
            summary.put("date_limite_depot", event.dateLimite());
            document.setResumeAnalyse(summary);
            documentRepository.save(document);
        }, () -> log.warn("Document AO introuvable pour l'analyse : {}", event.documentId()));
    }
}
