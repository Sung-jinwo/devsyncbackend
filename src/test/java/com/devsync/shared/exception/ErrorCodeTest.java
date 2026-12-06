package com.devsync.shared.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

/**
 * El catálogo es la fuente única de la relación código-mensaje-estado.
 * Estas verificaciones impiden reintroducir códigos ambiguos, que es lo que
 * ocurría antes de centralizar los errores.
 */
class ErrorCodeTest {

    @Test
    void everyCodeIsUnique() {
        Set<String> codes = java.util.Arrays.stream(ErrorCode.values())
                .map(ErrorCode::code)
                .collect(Collectors.toSet());
        assertThat(codes).hasSameSizeAs(ErrorCode.values());
    }

    @Test
    void everyMessageIsUnique() {
        Set<String> messages = java.util.Arrays.stream(ErrorCode.values())
                .map(ErrorCode::message)
                .collect(Collectors.toSet());
        assertThat(messages).hasSameSizeAs(ErrorCode.values());
    }

    @Test
    void everyEntryHasStatusCodeAndMessage() {
        for (ErrorCode error : ErrorCode.values()) {
            assertThat(error.status()).as("status of %s", error).isNotNull();
            assertThat(error.code()).as("code of %s", error).isNotBlank();
            assertThat(error.message()).as("message of %s", error).isNotBlank();
        }
    }
}
