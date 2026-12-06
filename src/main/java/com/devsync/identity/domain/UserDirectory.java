package com.devsync.identity.domain;

import java.util.UUID;

public interface UserDirectory {

    boolean exists(UUID userId);

    Role roleOf(UUID userId);
}
