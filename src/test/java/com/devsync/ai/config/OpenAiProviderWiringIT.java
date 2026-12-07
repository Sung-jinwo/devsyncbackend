package com.devsync.ai.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.devsync.ai.adapter.OpenAiSemanticAiAssistant;
import com.devsync.ai.domain.AiAssistant;

/**
 * Comprueba que activar {@code devsync.ai.provider=openai} selecciona el
 * adaptador semántico como bean primario (sin ambigüedad con el determinista) y
 * que con contexto vacío no se hace ninguna llamada de red.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:devsync_openai;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "devsync.ai.provider=openai",
        "devsync.ai.api-key=test-key",
        "devsync.ai.base-url=http://127.0.0.1:1/v1"
})
@ActiveProfiles("test")
class OpenAiProviderWiringIT {

    @Autowired
    private AiAssistant assistant;

    @Autowired
    private AiProperties properties;

    @Test
    void selectsTheSemanticAdapterWhenTheProviderIsOpenAi() {
        assertThat(assistant).isInstanceOf(OpenAiSemanticAiAssistant.class);
        assertThat(properties.provider()).isEqualTo("openai");
        assertThat(properties.chatModel()).isEqualTo("gpt-4o-mini");

        var answer = assistant.answerQuestion("¿qué pasa con el proyecto?", List.of());

        assertThat(answer.answer()).isEqualTo("Información insuficiente en el contexto autorizado.");
        assertThat(answer.sources()).isEmpty();
    }
}
