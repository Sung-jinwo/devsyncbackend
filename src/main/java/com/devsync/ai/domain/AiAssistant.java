package com.devsync.ai.domain;

import java.util.List;
import java.util.UUID;

public interface AiAssistant {

    List<SimilarTask> findSimilarTasks(String proposedTitle, List<TaskCandidate> candidates);

    String summarizeDailyUpdates(List<DailyFact> updates);

    AssistantAnswer answerQuestion(String question, List<ContextItem> context);

    record TaskCandidate(UUID id, String title) {}
    record SimilarTask(UUID id, String title, double score) {}
    record DailyFact(UUID id, String completedWork, String plannedWork, String blockers, String supportNeeded) {}
    record ContextItem(String type, UUID id, String content) {}
    record AssistantAnswer(String answer, List<ContextItem> sources) {}
}
