package com.buendia.event_driven_consumer;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {
    "aws.sqs.queue-url=https://sqs.sa-east-1.amazonaws.com/000000000000/test-queue",
    "aws.region=sa-east-1"
})
class EventDrivenConsumerApplicationTests {

    @Test
    void contextLoads() {
    }
}
