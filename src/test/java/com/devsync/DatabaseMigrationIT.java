package com.devsync;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.util.HashSet;
import java.util.Set;
import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class DatabaseMigrationIT {

    @Autowired
    private DataSource dataSource;

    @Test
    void flywayCreatesEveryMvpTable() throws Exception {
        Set<String> tables = new HashSet<>();

        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metadata = connection.getMetaData();
            try (ResultSet result = metadata.getTables(null, "public", "%", new String[] {"TABLE"})) {
                while (result.next()) {
                    tables.add(result.getString("TABLE_NAME").toLowerCase());
                }
            }
        }

        assertThat(tables).contains(
                "users",
                "projects",
                "project_members",
                "tasks",
                "task_dependencies",
                "task_blockers",
                "task_activities",
                "daily_updates",
                "technical_decisions",
                "duplicate_reviews",
                "ai_interactions");
    }
}
