package com.devsync.daily.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devsync.ai.domain.AiAssistant;
import com.devsync.ai.domain.AiAssistant.DailyFact;
import com.devsync.daily.domain.DailyContextDirectory;
import com.devsync.daily.domain.DailyUpdateEntity;
import com.devsync.daily.persistence.DailyUpdateRepository;
import com.devsync.project.application.ProjectAccessPolicy;
import com.devsync.shared.exception.ApiException;
import com.devsync.shared.exception.ErrorCode;

@Service
public class DailyService implements DailyContextDirectory {
    private final DailyUpdateRepository updates;
    private final ProjectAccessPolicy access;
    private final AiAssistant assistant;

    DailyService(DailyUpdateRepository updates, ProjectAccessPolicy access, AiAssistant assistant) {
        this.updates = updates; this.access = access; this.assistant = assistant;
    }

    @Transactional
    public DailyView create(UUID actorId, UUID projectId, DailyCommand command) {
        access.requireMember(projectId, actorId);
        if (updates.existsByProjectIdAndUserIdAndUpdateDate(projectId, actorId, command.updateDate())) duplicate();
        try {
            return view(updates.saveAndFlush(new DailyUpdateEntity(projectId, actorId, command.updateDate(),
                    command.completedWork(), command.plannedWork(), command.blockers(), command.supportNeeded())));
        } catch (DataIntegrityViolationException exception) {
            duplicate(); return null;
        }
    }

    @Transactional(readOnly = true)
    public List<DailyView> list(UUID actorId, UUID projectId, LocalDate date) {
        access.requireMember(projectId, actorId);
        List<DailyUpdateEntity> result = date == null
                ? updates.findAllByProjectIdOrderByUpdateDateDescCreatedAtAsc(projectId)
                : updates.findAllByProjectIdAndUpdateDateOrderByCreatedAtAsc(projectId, date);
        return result.stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public DailySummary summary(UUID actorId, UUID projectId, LocalDate date) {
        access.requireMember(projectId, actorId);
        List<DailyUpdateEntity> result = updates.findAllByProjectIdAndUpdateDateOrderByCreatedAtAsc(projectId, date);
        List<DailyFact> facts = result.stream().map(item -> new DailyFact(item.id(), item.completedWork(),
                item.plannedWork(), item.blockers(), item.supportNeeded())).toList();
        long blockers = result.stream().filter(item -> item.blockers() != null).count();
        List<SourceReference> sources = result.stream().map(item -> new SourceReference("DAILY_UPDATE", item.id())).toList();
        return new DailySummary(date, result.size(), blockers, assistant.summarizeDailyUpdates(facts), sources);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DailyContext> updates(UUID projectId) {
        return updates.findAllByProjectIdOrderByUpdateDateDescCreatedAtAsc(projectId).stream()
                .map(item -> new DailyContext(item.id(), item.updateDate(), item.completedWork(), item.plannedWork(),
                        item.blockers(), item.supportNeeded(), item.createdAt()))
                .toList();
    }

    private void duplicate() { throw new ApiException(ErrorCode.DAILY_ALREADY_EXISTS); }
    private DailyView view(DailyUpdateEntity item) { return new DailyView(item.id(), item.projectId(), item.userId(), item.updateDate(), item.completedWork(), item.plannedWork(), item.blockers(), item.supportNeeded(), item.createdAt()); }

    public record DailyCommand(LocalDate updateDate, String completedWork, String plannedWork, String blockers, String supportNeeded) {}
    public record DailyView(UUID id, UUID projectId, UUID userId, LocalDate updateDate, String completedWork, String plannedWork, String blockers, String supportNeeded, Instant createdAt) {}
    public record SourceReference(String type, UUID id) {}
    public record DailySummary(LocalDate date, int updateCount, long blockerCount, String summary, List<SourceReference> sources) {}
}
