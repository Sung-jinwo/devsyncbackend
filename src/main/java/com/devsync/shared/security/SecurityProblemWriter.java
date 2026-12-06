package com.devsync.shared.security;

import java.io.IOException;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import com.devsync.shared.exception.ErrorCode;

/**
 * Escribe respuestas Problem Details para los rechazos del filtro de
 * seguridad, reutilizando el catálogo de errores de la API.
 */
@Component
public class SecurityProblemWriter {

    public void unauthorized(HttpServletResponse response) throws IOException {
        write(response, ErrorCode.AUTHENTICATION_REQUIRED);
    }

    public void forbidden(HttpServletResponse response) throws IOException {
        write(response, ErrorCode.ACCESS_DENIED);
    }

    private void write(HttpServletResponse response, ErrorCode error) throws IOException {
        int status = error.status().value();
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter().write("{\"status\":" + status
                + ",\"code\":\"" + error.code()
                + "\",\"detail\":\"" + error.message() + "\"}");
    }
}
