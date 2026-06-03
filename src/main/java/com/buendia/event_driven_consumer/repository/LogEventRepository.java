package com.buendia.event_driven_consumer.repository;

import com.buendia.event_driven_consumer.domain.LogEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositório JPA para persistência dos eventos de log consumidos da fila SQS.
 *
 * Herda operações padrão de CRUD do JpaRepository:
 * - save(LogEvent)          : persiste ou atualiza um evento
 * - findById(eventId)       : busca por ID
 * - findAll()               : lista todos os eventos persistidos
 * - existsById(eventId)     : verifica se um evento já foi processado (evita duplicatas)
 */
@Repository
public interface LogEventRepository extends JpaRepository<LogEvent, String> {
}
