package ma.btptender.appeloffre.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;
import ma.btptender.appeloffre.dto.AnalysisCompletedEvent;
import ma.btptender.appeloffre.entity.DocumentAO;
import ma.btptender.appeloffre.repository.DocumentAORepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AnalysisCompletedConsumerTest {

    @Mock private DocumentAORepository repository;
    @InjectMocks private AnalysisCompletedConsumer consumer;

    private final AnalysisCompletedEvent event = new AnalysisCompletedEvent(
            "COMPLETED", null, 99L, "Texte extrait", true,
            List.of("Grue"), List.of("Classe 2"), List.of("CNSS"), "2027-01-10T09:30:00");

    @Test
    void savesExtractedDocument() {
        DocumentAO document = new DocumentAO();
        when(repository.findById(99L)).thenReturn(Optional.of(document));
        consumer.consume(event);
        assertEquals("Texte extrait", document.getTexteExtrait());
        assertTrue(document.isEstScanne());
        assertEquals(List.of("Grue"), document.getResumeAnalyse().get("exigences_techniques"));
        assertEquals(List.of("Classe 2"), document.getResumeAnalyse().get("qualifications_requises"));
        assertEquals(List.of("CNSS"), document.getResumeAnalyse().get("pieces_administratives"));
        assertEquals("2027-01-10T09:30:00", document.getResumeAnalyse().get("date_limite_depot"));
        verify(repository).save(document);
    }

    @Test
    void ignoresMissingDocument() {
        when(repository.findById(99L)).thenReturn(Optional.empty());
        consumer.consume(event);
        verify(repository, never()).save(any());
    }
}
