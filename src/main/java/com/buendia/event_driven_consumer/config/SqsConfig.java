package com.buendia.event_driven_consumer.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;

/**
 * Configuração do AWS SQS Client.
 *
 * Usa DefaultCredentialsProvider, que busca credenciais nas seguintes fontes (em ordem):
 * 1. Variáveis de ambiente (AWS_ACCESS_KEY_ID, AWS_SECRET_ACCESS_KEY)
 * 2. Arquivo ~/.aws/credentials
 * 3. IAM Role (EC2, ECS, Lambda)
 */
@Slf4j
@Configuration
public class SqsConfig {

    @Value("${aws.region:sa-east-1}")
    private String awsRegion;

    @Bean
    public SqsClient sqsClient() {
        log.info("Inicializando SQS Client para região: {}", awsRegion);
        return SqsClient.builder()
                .credentialsProvider(DefaultCredentialsProvider.create())
                .region(Region.of(awsRegion))
                .build();
    }
}
