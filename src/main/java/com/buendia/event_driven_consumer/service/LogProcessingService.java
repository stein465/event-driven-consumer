package com.buendia.event_driven_consumer.service;

import com.buendia.event_driven_consumer.domain.LogEvent;
import com.buendia.event_driven_consumer.repository.LogEventRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * PADRÃO SUBSCRIBER:
 *
 * Este serviço é o Subscriber — recebe o LogEvent desserializado pelo Consumer
 * e executa a lógica de negócio: persistir o evento no banco de dados.
 *
 * O LogProcessingService não conhece a fila SQS nem como a mensagem chegou.
 * Sua única responsabilidade é processar o evento recebido.
 *
 * Isso permite adicionar novos comportamentos (enviar e-mail, notificar analytics)
 * sem alterar o Consumer — basta criar novos Services.
 */
@Slf4j
@Service
public class LogProcessingService {

    private final LogEventRepository logEventRepository;

    public LogProcessingService(LogEventRepository logEventRepository) {
        this.logEventRepository = logEventRepository;
    }

    /**
     * Persiste o LogEvent no banco de dados.
     * Ignora eventos já processados (idempotência via eventId).
     *
     * @param logEvent Evento desserializado recebido da fila SQS
     */
    public void process(LogEvent logEvent) {
        if (logEventRepository.existsById(logEvent.getEventId())) {
            log.warn("Evento já processado, ignorando. EventId: {}", logEvent.getEventId());
            return;
        }

        logEvent.setProcessedAt(LocalDateTime.now());
        logEventRepository.save(logEvent);

        log.info("Evento persistido com sucesso. EventId: {}, UserId: {}, Action: {}, Timestamp: {}",
                logEvent.getEventId(), logEvent.getUserId(), logEvent.getAction(), logEvent.getTimestamp());
    }
}
