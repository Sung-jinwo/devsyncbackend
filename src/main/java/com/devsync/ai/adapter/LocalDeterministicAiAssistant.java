package com.devsync.ai.adapter;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.devsync.ai.domain.AiAssistant;

@Component
public class LocalDeterministicAiAssistant implements AiAssistant {

    private static final double DUPLICATE_THRESHOLD = 0.50;

    @Override
    public List<SimilarTask> findSimilarTasks(String proposedTitle, List<TaskCandidate> candidates) {
        Set<String> proposed = tokens(proposedTitle);
        return candidates.stream()
                .map(candidate -> new SimilarTask(candidate.id(), candidate.title(), similarity(proposed, tokens(candidate.title()))))
                .filter(candidate -> candidate.score() >= DUPLICATE_THRESHOLD)
                .sorted((left, right) -> Double.compare(right.score(), left.score()))
                .toList();
    }

    @Override
    public String summarizeDailyUpdates(List<DailyFact> updates) {
        if (updates.isEmpty()) return "No hay actualizaciones para la fecha solicitada.";
        return updates.stream()
                .map(update -> "Realizado: " + update.completedWork() + "; Siguiente: " + update.plannedWork()
                        + optional("; Bloqueo: ", update.blockers()) + optional("; Apoyo: ", update.supportNeeded()))
                .reduce((left, right) -> left + " | " + right)
                .orElseThrow();
    }

    private String optional(String prefix, String value) {
        return value == null || value.isBlank() ? "" : prefix + value;
    }

    @Override
    public AssistantAnswer answerQuestion(String question, List<ContextItem> context) {
        Set<String> query = tokens(question);
        List<ContextItem> matching = context.stream()
                .filter(item -> tokens(item.content()).stream().anyMatch(token -> token.length() > 2 && query.contains(token)))
                .toList();
        if (matching.isEmpty()) return new AssistantAnswer("Información insuficiente en el contexto autorizado.", List.of());
        String answer = matching.stream().map(ContextItem::content).reduce((a, b) -> a + " | " + b).orElseThrow();
        return new AssistantAnswer(answer, matching);
    }

    private double similarity(Set<String> left, Set<String> right) {
        if (left.isEmpty() || right.isEmpty()) return 0;
        Set<String> intersection = new HashSet<>(left);
        intersection.retainAll(right);
        Set<String> union = new HashSet<>(left);
        union.addAll(right);
        return (double) intersection.size() / union.size();
    }

    private Set<String> tokens(String text) {
        String normalized = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^a-z0-9]+", " ")
                .strip();
        if (normalized.isEmpty()) return Set.of();
        return new HashSet<>(Arrays.asList(normalized.split("\\s+")));
    }
}
