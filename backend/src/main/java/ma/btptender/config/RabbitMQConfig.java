package ma.btptender.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String AO_EXCHANGE = "btp.ao.exchange";
    public static final String AO_DOCUMENT_UPLOADED_QUEUE = "ao.document.uploaded.queue";
    public static final String AO_DOCUMENT_UPLOADED_ROUTING_KEY = "ao.document.uploaded";
    public static final String AO_ANALYSIS_COMPLETED_QUEUE = "ao.analysis.completed.queue";
    public static final String AO_ANALYSIS_COMPLETED_ROUTING_KEY = "ao.analysis.completed";

    @Bean
    public TopicExchange aoExchange() {
        return new TopicExchange(AO_EXCHANGE, true, false);
    }

    @Bean
    public Queue aoDocumentUploadedQueue() {
        return new Queue(AO_DOCUMENT_UPLOADED_QUEUE, true);
    }

    @Bean
    public Binding aoDocumentUploadedBinding(Queue aoDocumentUploadedQueue, TopicExchange aoExchange) {
        return BindingBuilder.bind(aoDocumentUploadedQueue)
                .to(aoExchange)
                .with(AO_DOCUMENT_UPLOADED_ROUTING_KEY);
    }

    @Bean
    public Queue aoAnalysisCompletedQueue() {
        return new Queue(AO_ANALYSIS_COMPLETED_QUEUE, true);
    }

    @Bean
    public Binding aoAnalysisCompletedBinding(Queue aoAnalysisCompletedQueue, TopicExchange aoExchange) {
        return BindingBuilder.bind(aoAnalysisCompletedQueue)
                .to(aoExchange)
                .with(AO_ANALYSIS_COMPLETED_ROUTING_KEY);
    }

    @Bean
    public MessageConverter jackson2JsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(messageConverter);
        return rabbitTemplate;
    }
}
