package ma.btptender.appeloffre.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ma.btptender.appeloffre.dto.DocumentUploadedEvent;
import ma.btptender.config.RabbitMQConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class AppelOffreEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public void publishDocumentUploaded(DocumentUploadedEvent event) {
        log.info("Publication de l'événement {} pour l'AO {} (documentId={})",
                RabbitMQConfig.AO_DOCUMENT_UPLOADED_ROUTING_KEY,
                event.reference(),
                event.documentId());
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.AO_EXCHANGE,
                RabbitMQConfig.AO_DOCUMENT_UPLOADED_ROUTING_KEY,
                event);
    }
}
