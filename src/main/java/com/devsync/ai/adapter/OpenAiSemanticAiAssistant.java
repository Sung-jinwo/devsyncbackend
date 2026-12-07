package com.devsync.ai.adapter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.devsync.ai.config.AiProperties;
import com.devsync.ai.domain.AiAssistant;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * RAG semántico: genera embeddings del contexto ya autorizado por
 * {@code AssistantService}, rankea por similitud coseno y pide al modelo una
 * respuesta citando sólo las fuentes seleccionadas.
 *
 * <p>Se activa con {@code devsync.ai.provider=openai}. La detección de
 * duplicados y el resumen de dailies siguen siendo deterministas para no
 * depender del proveedor. Ante cualquier fallo del proveedor (credenciales,
 * timeout, respuesta inválida) se delega al adaptador determinista.
 */
@Component
@Primary
@ConditionalOnProperty(prefix = "devsync.ai", name = "provider", havingValue = "openai")
public class OpenAiSemanticAiAssistant implements AiAssistant {

    private static final Logger LOG = LoggerFactory.getLogger(OpenAiSemanticAiAssistant.class);
    private static final int MAX_CHARS_PER_SOURCE = 2_000;

    private static final String SYSTEM_PROMPT = """
            Eres el asistente de DevSync. Responde en español usando SOLO las fuentes numeradas.
            Si las fuentes no alcanzan para responder, dilo sin inventar datos.
            Devuelve un objeto JSON con esta forma exacta: {"answer": "...", "sources": [1, 2]}
            En "sources" van únicamente los números de las fuentes que usaste.
            """;

    private final RestClient client;
    private final AiProperties properties;
    private final LocalDeterministicAiAssistant deterministic;
    private final ObjectMapper mapper;
    private final boolean enabled;

    public OpenAiSemanticAiAssistant(
            RestClient aiRestClient,
            AiProperties properties,
            LocalDeterministicAiAssistant deterministic,
            ObjectMapper mapper) {
        this.client = aiRestClient;
        this.properties = properties;
        this.deterministic = deterministic;
        this.mapper = mapper;
        this.enabled = !properties.apiKey().isBlank();
        if (!enabled) {
            LOG.warn("devsync.ai.provider=openai sin API key: se usará el asistente determinista.");
        }
    }

    @Override
    public List<SimilarTask> findSimilarTasks(String proposedTitle, List<TaskCandidate> candidates) {
        return deterministic.findSimilarTasks(proposedTitle, candidates);
    }

    @Override
    public String summarizeDailyUpdates(List<DailyFact> updates) {
        return deterministic.summarizeDailyUpdates(updates);
    }

    @Override
    public AssistantAnswer answerQuestion(String question, List<ContextItem> context) {
        if (question == null || question.isBlank()) {
            return new AssistantAnswer("Escribe una pregunta para el asistente.", List.of());
        }
        if (!enabled || context.isEmpty()) {
            return deterministic.answerQuestion(question, context);
        }
        try {
            List<ContextItem> scoped = context.size() <= properties.maxContextItems()
                    ? context
                    : context.subList(0, properties.maxContextItems());

            List<String> inputs = new ArrayList<>(scoped.size() + 1);
            inputs.add(question);
            for (ContextItem item : scoped) {
                inputs.add(truncate(item.content()));
            }

            List<List<Double>> vectors = embedAll(inputs);
            List<Double> query = vectors.get(0);

            List<Scored> scored = new ArrayList<>(scoped.size());
            for (int index = 0; index < scoped.size(); index++) {
                double score = cosine(query, vectors.get(index + 1));
                if (score >= properties.minScore()) {
                    scored.add(new Scored(scoped.get(index), score));
                }
            }

            List<ContextItem> selected = scored.stream()
                    .sorted(Comparator.comparingDouble(Scored::score).reversed())
                    .limit(properties.topK())
                    .map(Scored::item)
                    .toList();
            if (selected.isEmpty()) {
                return deterministic.answerQuestion(question, context);
            }
            return askModel(question, selected);
        } catch (RuntimeException exception) {
            LOG.warn("El proveedor de IA falló ({}): se usa la respuesta determinista", exception.getMessage());
            return deterministic.answerQuestion(question, context);
        }
    }

    private List<List<Double>> embedAll(List<String> inputs) {
        Map<String, Object> body = Map.of(
                "model", properties.embeddingModel(),
                "input", inputs);
        JsonNode response = client.post()
                .uri("/embeddings")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);
        if (response == null || !response.has("data") || !response.get("data").isArray()) {
            throw new IllegalStateException("respuesta de embeddings inválida");
        }
        List<List<Double>> vectors = new ArrayList<>();
        for (JsonNode item : response.get("data")) {
            JsonNode embedding = item.path("embedding");
            if (!embedding.isArray()) {
                throw new IllegalStateException("embedding inválido");
            }
            List<Double> vector = new ArrayList<>(embedding.size());
            for (JsonNode value : embedding) {
                vector.add(value.asDouble());
            }
            vectors.add(vector);
        }
        if (vectors.size() != inputs.size()) {
            throw new IllegalStateException("embeddings incompletos");
        }
        return vectors;
    }

    private AssistantAnswer askModel(String question, List<ContextItem> sources) {
        StringBuilder prompt = new StringBuilder("Pregunta: ").append(question).append("\n\nFuentes:\n");
        for (int index = 0; index < sources.size(); index++) {
            prompt.append('[').append(index + 1).append("] (")
                    .append(sources.get(index).type()).append(") ")
                    .append(truncate(sources.get(index).content()))
                    .append('\n');
        }

        Map<String, Object> body = Map.of(
                "model", properties.chatModel(),
                "temperature", 0,
                "response_format", Map.of("type", "json_object"),
                "messages", List.of(
                        Map.of("role", "system", "content", SYSTEM_PROMPT),
                        Map.of("role", "user", "content", prompt.toString())));

        JsonNode response = client.post()
                .uri("/chat/completions")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);
        String content = response == null
                ? ""
                : response.path("choices").path(0).path("message").path("content").asText("");
        if (content.isBlank()) {
            throw new IllegalStateException("respuesta del modelo vacía");
        }

        JsonNode parsed = mapper.readTree(content);
        String answer = parsed.path("answer").asText("").strip();
        if (answer.isEmpty()) {
            throw new IllegalStateException("el modelo no devolvió respuesta");
        }

        List<ContextItem> cited = new ArrayList<>();
        for (JsonNode index : parsed.path("sources")) {
            int position = index.asInt(-1) - 1;
            if (position >= 0 && position < sources.size()) {
                ContextItem item = sources.get(position);
                if (!cited.contains(item)) {
                    cited.add(item);
                }
            }
        }
        return new AssistantAnswer(answer, List.copyOf(cited.isEmpty() ? sources : cited));
    }

    private double cosine(List<Double> left, List<Double> right) {
        int size = Math.min(left.size(), right.size());
        double dot = 0;
        double normLeft = 0;
        double normRight = 0;
        for (int index = 0; index < size; index++) {
            double x = left.get(index);
            double y = right.get(index);
            dot += x * y;
            normLeft += x * x;
            normRight += y * y;
        }
        if (normLeft == 0 || normRight == 0) {
            return 0;
        }
        return dot / (Math.sqrt(normLeft) * Math.sqrt(normRight));
    }

    private String truncate(String content) {
        if (content == null) {
            return "";
        }
        return content.length() <= MAX_CHARS_PER_SOURCE ? content : content.substring(0, MAX_CHARS_PER_SOURCE);
    }

    private record Scored(ContextItem item, double score) {}
}
