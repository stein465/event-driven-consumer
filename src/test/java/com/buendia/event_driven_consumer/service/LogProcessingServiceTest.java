package com.buendia.event_driven_consumer.service;

import com.buendia.event_driven_consumer.domain.LogEvent;
import com.buendia.event_driven_consumer.repository.LogEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LogProcessingServiceTest {

    @Mock
    private LogEventRepository logEventRepository;

    @InjectMocks
    private LogProcessingService logProcessingService;

    @Test
    void devePersistirEventoComProcessedAt() {
        LogEvent logEvent = new LogEvent("evt-001", LocalDateTime.now(), "user123", "LOGIN", null);

        when(logEventRepository.existsById("evt-001")).thenReturn(false);

        logProcessingService.process(logEvent);

        ArgumentCaptor<LogEvent> captor = ArgumentCaptor.forClass(LogEvent.class);
        verify(logEventRepository).save(captor.capture());

        LogEvent salvo = captor.getValue();
        assertNotNull(salvo.getProcessedAt());
        assertEquals("user123", salvo.getUserId());
        assertEquals("LOGIN", salvo.getAction());
    }

    @Test
    void deveIgnorarEventoDuplicado() {
        LogEvent logEvent = new LogEvent("evt-duplicado", LocalDateTime.now(), "user123", "LOGIN", null);

        when(logEventRepository.existsById("evt-duplicado")).thenReturn(true);

        logProcessingService.process(logEvent);

        verify(logEventRepository, never()).save(any());
    }
}
