package com.devsync.project.domain;

import java.util.UUID;

public interface ProjectDirectory {
    boolean exists(UUID projectId);
}
