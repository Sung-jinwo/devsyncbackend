package com.devsync.decision.domain;
import java.time.Instant; import java.util.List; import java.util.UUID;
public interface DecisionContextDirectory { List<DecisionContext> decisions(UUID projectId); record DecisionContext(UUID id,String title,String context,String decision,String justification,Instant createdAt){} }
