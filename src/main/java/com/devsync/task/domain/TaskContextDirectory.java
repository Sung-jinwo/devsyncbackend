package com.devsync.task.domain;
import java.time.Instant; import java.util.List; import java.util.UUID;
public interface TaskContextDirectory{List<TaskContext> tasks(UUID projectId);record TaskContext(UUID id,String title,String description,String status,Instant updatedAt){}}
