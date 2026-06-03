package com.buendia.event_driven_consumer.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Entidade de domínio que representa um evento de log consumido da fila SQS.
 *
 * Campos recebidos do Publisher:
 * - eventId    : identificador único gerado pelo Publisher
 * - timestamp  : momento em que o evento foi criado no Publisher
 * - userId     : identificador do usuário que gerou o evento
 * - action     : ação realizada (ex: LOGIN, LOGOUT, PURCHASE)
 *
 * Campo gerado pelo Consumer:
 * - processedAt: momento em que o Consumer processou e persistiu o evento
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "log_events")
public class LogEvent {

    @Id
    private String eventId;

    private LocalDateTime timestamp;
    private String userId;
    private String action;
    private LocalDateTime processedAt;
}
