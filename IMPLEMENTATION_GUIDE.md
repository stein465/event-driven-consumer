# Consumer — Padrão Subscriber com Spring Boot e AWS SQS

## Visão Geral

Este serviço é o **lado Consumer** da arquitetura orientada a eventos.
Ele lê mensagens da fila AWS SQS publicadas pelo [event-driven-development](https://github.com/stein465/event-driven-development) (Publisher),
desserializa cada mensagem como `LogEvent` e persiste no banco de dados H2.

---

## Relação com o Publisher

```
[Publisher]  POST /logs  →  AWS SQS  →  [Consumer]  →  Banco H2
```

Os dois projetos são **independentes** — o Publisher não sabe que o Consumer existe,
e o Consumer não sabe como o evento foi gerado. Essa é a essência do Pub-Sub.

---

## Padrões Implementados

### Subscriber (Publisher-Subscriber)
`LogEventConsumer` realiza polling periódico na fila SQS e delega cada mensagem
ao `LogProcessingService`. O Consumer não conhece a origem do evento — apenas o processa.

### Repository (acesso a dados)
`LogEventRepository` abstrai a camada de persistência. O `LogProcessingService`
não conhece SQL nem H2 — apenas chama `save()` e `existsById()`.

### Idempotência
Antes de persistir, o `LogProcessingService` verifica se o `eventId` já existe no banco.
Isso garante que mensagens duplicadas (redelivery do SQS) não sejam processadas duas vezes.

---

## Arquitetura em Camadas

```
AWS SQS
    │
    │  mensagem JSON (LogEvent)
    ▼
┌─────────────────────────────────┐
│  CONSUMER  (LogEventConsumer)   │  Polling agendado → desserializa → delega
└──────────────┬──────────────────┘
               │
               ▼
┌─────────────────────────────────┐
│  SERVICE   (LogProcessingService)│  Idempotência → persiste → loga
└──────────────┬──────────────────┘
               │
               ▼
┌─────────────────────────────────┐
│  REPOSITORY (LogEventRepository)│  JPA → H2 em memória
└─────────────────────────────────┘
```

---

## Fluxo de Processamento

```
T0  LogEventConsumer faz polling na fila (a cada 5 segundos, long polling 20s)
      └─ Recebe até 10 mensagens por vez

T1  Para cada mensagem:
      └─ Desserializa JSON → LogEvent

T2  Delega ao LogProcessingService
      └─ Verifica se eventId já existe no banco (idempotência)
      └─ Define processedAt = agora
      └─ Persiste o LogEvent no H2

T3  Deleta a mensagem da fila (confirma o processamento)
      └─ Se T2 falhar, a mensagem permanece na fila e será reprocessada
```

---

## Estrutura de Arquivos

```
src/main/java/com/buendia/event_driven_consumer/
├── consumer/
│   └── LogEventConsumer.java       # Polling SQS + desserialização
├── service/
│   └── LogProcessingService.java   # Idempotência + persistência
├── repository/
│   └── LogEventRepository.java     # Interface JPA (CRUD automático)
├── domain/
│   └── LogEvent.java               # Entidade JPA (tabela log_events)
├── config/
│   └── SqsConfig.java              # Bean do SqsClient
└── EventDrivenConsumerApplication.java
```

---

## Responsabilidade de Cada Camada

| Camada | Classe | Responsabilidade |
|--------|--------|-----------------|
| Consumer | `LogEventConsumer` | Polling SQS, desserialização, deleção da mensagem |
| Service | `LogProcessingService` | Idempotência, enriquecimento (processedAt), persistência |
| Repository | `LogEventRepository` | Acesso ao banco via JPA |
| Domain | `LogEvent` | Entidade persistida (tabela `log_events`) |
| Config | `SqsConfig` | Configura o bean `SqsClient` |

---

## Modelos de Dados

### Mensagem recebida da fila (JSON publicado pelo Publisher)

```json
{
  "eventId": "f47ac10b-58cc-4372-a567-0e02b2c3d479",
  "timestamp": "2024-05-28T15:30:45.123456",
  "userId": "user123",
  "action": "LOGIN"
}
```

### Entidade persistida no banco H2 (tabela `log_events`)

| Campo | Tipo | Origem |
|-------|------|--------|
| `event_id` | VARCHAR (PK) | Publisher |
| `timestamp` | DATETIME | Publisher |
| `user_id` | VARCHAR | Publisher |
| `action` | VARCHAR | Publisher |
| `processed_at` | DATETIME | Consumer (gerado aqui) |

---

## Configuração de Portas

| Serviço | Porta | Observação |
|---------|-------|-----------|
| Publisher (event-driven-development) | **8080** | Recebe POST /logs |
| Consumer (event-driven-consumer) | **8081** | Não expõe endpoints HTTP |
| H2 Console (Publisher) | 8080/h2-console | Banco do Publisher |
| H2 Console (Consumer) | **8081/h2-console** | Banco do Consumer |

> Para rodar os dois projetos simultaneamente, cada um deve estar em uma porta diferente.
> A porta do Consumer é definida em `application.properties` com `server.port=8081`.

---

## Banco de Dados H2

O H2 é um banco de dados **em memória** — os dados são perdidos ao reiniciar a aplicação.
É ideal para demonstrações e testes, pois não requer instalação.

### Acesso ao Console H2 (Consumer)
```
URL:      http://localhost:8081/h2-console
JDBC URL: jdbc:h2:mem:consumerdb
Usuário:  sa
Senha:    (vazio)
```

### Diferença entre Publisher e Consumer
- Publisher usa `mem:testdb` — banco diferente para não conflitar
- Consumer usa `mem:consumerdb`
- Cada instância tem seu próprio banco isolado em memória

### Configuração aplicada (`application.properties`)
```properties
spring.datasource.url=jdbc:h2:mem:consumerdb
spring.datasource.driver-class-name=org.h2.Driver
spring.datasource.username=sa
spring.datasource.password=
spring.jpa.database-platform=org.hibernate.dialect.H2Dialect
spring.jpa.hibernate.ddl-auto=create-drop
spring.h2.console.enabled=true
spring.h2.console.path=/h2-console
```

> `ddl-auto=create-drop` cria as tabelas ao iniciar e as remove ao encerrar.

---

## Configuração do Polling SQS

```properties
# Intervalo entre cada ciclo de polling (em milissegundos)
sqs.polling.interval=5000

# Long polling: aguarda até 20 segundos por mensagens antes de retornar vazio
# Reduz custo (menos requisições vazias) e latência (responde assim que chega mensagem)
```

### Parâmetros do ReceiveMessage

| Parâmetro | Valor | Descrição |
|-----------|-------|-----------|
| `maxNumberOfMessages` | 10 | Máximo de mensagens por polling |
| `waitTimeSeconds` | 20 | Long polling — aguarda até 20s por mensagem |
| `fixedDelayString` | 5000ms | Intervalo entre o fim de um polling e o início do próximo |

---

## Como Executar

**1. Configurar credenciais AWS (PowerShell)**
```powershell
$env:AWS_ACCESS_KEY_ID     = "SUA_ACCESS_KEY"
$env:AWS_SECRET_ACCESS_KEY = "SUA_SECRET_KEY"
$env:AWS_REGION            = "sa-east-1"
$env:AWS_SQS_QUEUE_URL     = "https://sqs.sa-east-1.amazonaws.com/SEU_ACCOUNT_ID/NOME_DA_FILA"
```

**2. Executar o Consumer**
```bash
./mvnw spring-boot:run
```

**3. (Opcional) Executar o Publisher em paralelo**
```bash
# Em outro terminal, no diretório do Publisher:
./mvnw spring-boot:run
# Publisher sobe na porta 8080, Consumer na 8081
```

**4. Rodar os testes**
```bash
./mvnw test
```

---

## Tratamento de Erros

| Situação | Comportamento |
|----------|--------------|
| JSON inválido na mensagem | Log de erro, mensagem **não** deletada da fila |
| Falha ao persistir no banco | Log de erro, mensagem **não** deletada da fila |
| Evento duplicado (`eventId` já existe) | Log de aviso, mensagem deletada (já foi processada) |
| Falha na conexão com SQS | Log de erro, próximo polling tentará novamente |

> A mensagem só é deletada da fila **após** o processamento bem-sucedido.
> Em caso de falha, o SQS reentregará a mensagem após o `VisibilityTimeout` expirar.

---

## Stack

| Componente | Versão |
|-----------|--------|
| Java | 21 |
| Spring Boot | 4.0.6 |
| AWS SDK v2 (SQS) | 2.25.0 |
| Jackson | (gerenciado pelo Spring Boot) |
| Lombok | — |
| H2 | 2.3.232 |
| Mockito | — |
