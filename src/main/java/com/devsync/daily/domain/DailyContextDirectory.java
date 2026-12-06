package com.devsync.daily.domain;
import java.time.Instant; import java.time.LocalDate; import java.util.List; import java.util.UUID;
public interface DailyContextDirectory{List<DailyContext> updates(UUID projectId);record DailyContext(UUID id,LocalDate date,String completedWork,String plannedWork,String blockers,String supportNeeded,Instant createdAt){}}
