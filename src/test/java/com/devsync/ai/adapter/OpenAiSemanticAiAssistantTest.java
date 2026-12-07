package com.devsync.ai.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.devsync.ai.config.AiProperties;
import com.devsync.ai.domain.AiAssistant.ContextItem;

import tools.jackson.databind.ObjectMapper;

/**
 * Cubre el adaptador semántico sin llamar a ningún proveedor real: el
 * {@link MockRestServiceServer} intercepta los endpoints de embeddings y chat.
 *
 * <p>Lo importante que se verifica aquí es el contrato de resiliencia: cualquier
 * fallo del proveedor debe degradar al asistente determinista sin lanzar
 * excepciones hacia el controller.
 */
class OpenAiSemanticAiAssistantTest {

    private static final String BASE_URL = "https://api.test/v1";

    private MockRestServiceServer server;
    private RestClient.Builder builder;

    @BeforeEach
    void setUp() {
        builder = RestClient.builder().baseUrl(BASE_URL);
        server = MockRestServiceServer.bindTo(builder).build();
    }

    @Test
    void answersUsingTheMostSimilarContextItem() {
        OpenAiSemanticAiAssistant assistant = assistant("test-key");
        UUID decisionId = UUID.randomUUID();

        server.expect(requestTo(BASE_URL + "/embeddings"))
                .andRespond(withSuccess("""
                        {"data": [
                          {"embedding": [1.0, 0.0]},
                          {"embedding": [1.0, 0.0]},
                          {"embedding": [0.0, 1.0]}
                        ]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE_URL + "/chat/completions"))
                .andRespond(withSuccess("""
                        {"choices": [{"message": {"content": "{\\"answer\\": \\"Usamos PostgreSQL\\", \\"sources\\": [1]}"}}]}
                        """, MediaType.APPLICATION_JSON));

        var answer = assistant.answerQuestion("¿qué base de datos usamos?", List.of(
                new ContextItem("TECHNICAL_DECISION", decisionId,
                        "Decisión Base de datos: PostgreSQL. Mejor concurrencia."),
                new ContextItem("TASK", UUID.randomUUID(),
                        "Tarea Documentar la API con OpenAPI [PENDING]")));

        server.verify();
        assertThat(answer.answer()).isEqualTo("Usamos PostgreSQL");
        assertThat(answer.sources()).hasSize(1);
        assertThat(answer.sources().getFirst().id()).isEqualTo(decisionId);
    }

    @Test
    void fallsBackToDeterministicAnswerWhenTheProviderFails() {
        OpenAiSemanticAiAssistant assistant = assistant("test-key");

        server.expect(requestTo(BASE_URL + "/embeddings"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        var answer = assistant.answerQuestion("¿qué base de datos usamos?", List.of(
                new ContextItem("TECHNICAL_DECISION", UUID.randomUUID(),
                        "Decisión Base de datos: PostgreSQL. Mejor concurrencia.")));

        server.verify();
        assertThat(answer.answer()).contains("PostgreSQL");
        assertThat(answer.sources()).hasSize(1);
    }

    @Test
    void delegatesToDeterministicAnswerWithoutApiKey() {
        OpenAiSemanticAiAssistant assistant = assistant("");

        var answer = assistant.answerQuestion("¿qué base de datos usamos?", List.of(
                new ContextItem("TECHNICAL_DECISION", UUID.randomUUID(),
                        "Decisión Base de datos: PostgreSQL. Mejor concurrencia.")));

        server.verify();
        assertThat(answer.answer()).contains("PostgreSQL");
    }

    @Test
    void keepsDuplicateDetectionDeterministic() {
        OpenAiSemanticAiAssistant assistant = assistant("test-key");

        var similar = assistant.findSimilarTasks("Login con JWT", List.of(
                new com.devsync.ai.domain.AiAssistant.TaskCandidate(UUID.randomUUID(), "Implementar login con JWT")));

        server.verify();
        assertThat(similar).hasSize(1);
    }

    private OpenAiSemanticAiAssistant assistant(String apiKey) {
        AiProperties properties = new AiProperties("openai", BASE_URL, apiKey,
                "text-embedding-3-small", "gpt-4o-mini", 5, 0.2, 100);
        return new OpenAiSemanticAiAssistant(builder.build(), properties,
                new LocalDeterministicAiAssistant(), new ObjectMapper());
    }
}
