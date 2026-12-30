package ma.btptender.appeloffre.messaging;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import ma.btptender.appeloffre.dto.AnalysisCompletedEvent;
import org.junit.jupiter.api.Test;

class AnalysisCompletedEventTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void readsPythonPublishedFieldNames() throws Exception {
        AnalysisCompletedEvent event = mapper.readValue("""
                {"status":"COMPLETED", "appel_offre_id":42, "document_id":99,
                 "texte_extrait":"Texte", "est_scanne":true,
                 "exigences_techniques":["Grue"], "qualifications_requises":["Classe 2"],
                 "pieces_administratives":["CNSS"], "date_limite_depot":"2027-01-10T09:30:00",
                 "embedding":{"stored":true}}
                """, AnalysisCompletedEvent.class);
        assertEquals(42L, event.appelOffreId());
        assertEquals(99L, event.documentId());
        assertEquals("Texte", event.texteExtrait());
        assertTrue(event.estScanne());
        assertEquals(List.of("Grue"), event.exigencesTechniques());
        assertEquals(List.of("Classe 2"), event.qualifications());
        assertEquals(List.of("CNSS"), event.piecesExigees());
        assertEquals("2027-01-10T09:30:00", event.dateLimite());
    }

    @Test
    void acceptsCamelCaseAliases() throws Exception {
        AnalysisCompletedEvent event = mapper.readValue("""
                {"appelOffreId":42, "documentId":99, "texteExtrait":"Texte", "estScanne":false,
                 "exigencesTechniques":[], "qualifications":[], "piecesExigees":[], "dateLimite":null}
                """, AnalysisCompletedEvent.class);
        assertEquals(99L, event.documentId());
        assertEquals("Texte", event.texteExtrait());
        assertEquals(List.of(), event.piecesExigees());
    }
}
