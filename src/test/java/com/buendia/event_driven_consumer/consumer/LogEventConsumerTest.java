package com.buendia.event_driven_consumer.consumer;

import com.buendia.event_driven_consumer.domain.LogEvent;
import com.buendia.event_driven_consumer.service.LogProcessingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageResponse;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.datatype.jsr310.JavaTimeModule;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LogEventConsumerTest {

    @Mock
    private SqsClient sqsClient;

    @Mock
    private LogProcessingService logProcessingService;

    @InjectMocks
    private LogEventConsumer logEventConsumer;

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        ReflectionTestUtils.setField(logEventConsumer, "objectMapper", objectMapper);
        ReflectionTestUtils.setField(logEventConsumer, "queueUrl",
                "https://sqs.sa-east-1.amazonaws.com/000000000000/test-queue");
    }

    @Test
    void deveFazerPollingEProcessarMensagemValida() throws Exception {
        LogEvent logEvent = new LogEvent(
                "evt-001", LocalDateTime.now(), "user123", "LOGIN", null);

        String json = objectMapper.writeValueAsString(logEvent);

        Message message = Message.builder()
                .messageId("msg-001")
                .body(json)
                .receiptHandle("receipt-handle-001")
                .build();

        when(sqsClient.receiveMessage(any(ReceiveMessageRequest.class)))
                .thenReturn(ReceiveMessageResponse.builder().messages(List.of(message)).build());

        logEventConsumer.poll();

        verify(logProcessingService, times(1)).process(any(LogEvent.class));
        verify(sqsClient, times(1)).deleteMessage(any());
    }

    @Test
    void naoDeveDeletarMensagemEmCasoDeErroNaDesserializacao() {
        Message message = Message.builder()
                .messageId("msg-002")
                .body("json-invalido")
                .receiptHandle("receipt-handle-002")
                .build();

        when(sqsClient.receiveMessage(any(ReceiveMessageRequest.class)))
                .thenReturn(ReceiveMessageResponse.builder().messages(List.of(message)).build());

        logEventConsumer.poll();

        verify(logProcessingService, never()).process(any());
        verify(sqsClient, never()).deleteMessage(any());
    }

    @Test
    void naoDeveProcessarNadaQuandoFilaEstiverVazia() {
        when(sqsClient.receiveMessage(any(ReceiveMessageRequest.class)))
                .thenReturn(ReceiveMessageResponse.builder().messages(List.of()).build());

        logEventConsumer.poll();

        verify(logProcessingService, never()).process(any());
        verify(sqsClient, never()).deleteMessage(any());
    }
}
