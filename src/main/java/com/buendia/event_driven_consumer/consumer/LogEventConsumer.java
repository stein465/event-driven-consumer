package com.buendia.event_driven_consumer.consumer;

import com.buendia.event_driven_consumer.domain.LogEvent;
import com.buendia.event_driven_consumer.service.LogProcessingService;
import tools.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;

import java.util.List;

/**
 * PADRÃO SUBSCRIBER:
 *
 * Este componente é o Subscriber da arquitetura Pub-Sub.
 * Ele realiza polling periódico na fila SQS, desserializa cada mensagem
 * como LogEvent e delega o processamento ao LogProcessingService.
 *
 * Fluxo por mensagem:
 *   1. Receber mensagem da fila (polling a cada N ms)
 *   2. Desserializar JSON -> LogEvent
 *   3. Delegar ao LogProcessingService
 *   4. Deletar a mensagem da fila (confirmar o processamento)
 *
 * A deleção só ocorre após o processamento bem-sucedido.
 * Em caso de erro, a mensagem permanece na fila e será reprocessada.
 */
@Slf4j
@Component
public class LogEventConsumer {

    private final SqsClient sqsClient;
    private final ObjectMapper objectMapper;
    private final LogProcessingService logProcessingService;

    @Value("${aws.sqs.queue-url}")
    private String queueUrl;

    public LogEventConsumer(SqsClient sqsClient,
                            ObjectMapper objectMapper,
                            LogProcessingService logProcessingService) {
        this.sqsClient = sqsClient;
        this.objectMapper = objectMapper;
        this.logProcessingService = logProcessingService;
    }

    /**
     * Polling agendado na fila SQS.
     * fixedDelayString lê o intervalo do application.properties (sqs.polling.interval).
     * Long polling (waitTimeSeconds=20) reduz custo e latência.
     */
    @Scheduled(fixedDelayString = "${sqs.polling.interval:5000}")
    public void poll() {
        log.debug("Verificando fila SQS...");

        ReceiveMessageRequest request = ReceiveMessageRequest.builder()
                .queueUrl(queueUrl)
                .maxNumberOfMessages(10)
                .waitTimeSeconds(20)
                .build();

        List<Message> messages = sqsClient.receiveMessage(request).messages();

        if (messages.isEmpty()) {
            log.debug("Nenhuma mensagem na fila.");
            return;
        }

        log.info("{} mensagem(ns) recebida(s).", messages.size());

        for (Message message : messages) {
            processMessage(message);
        }
    }

    private void processMessage(Message message) {
        try {
            LogEvent logEvent = objectMapper.readValue(message.body(), LogEvent.class);

            log.info("Mensagem recebida. EventId: {}, UserId: {}, Action: {}, Timestamp: {}",
                    logEvent.getEventId(), logEvent.getUserId(), logEvent.getAction(), logEvent.getTimestamp());

            logProcessingService.process(logEvent);
            deleteMessage(message);

        } catch (Exception e) {
            log.error("Erro ao processar mensagem. MessageId: {}. A mensagem permanece na fila.",
                    message.messageId(), e);
        }
    }

    private void deleteMessage(Message message) {
        DeleteMessageRequest deleteRequest = DeleteMessageRequest.builder()
                .queueUrl(queueUrl)
                .receiptHandle(message.receiptHandle())
                .build();

        sqsClient.deleteMessage(deleteRequest);
        log.info("Mensagem deletada da fila. MessageId: {}", message.messageId());
    }
}
