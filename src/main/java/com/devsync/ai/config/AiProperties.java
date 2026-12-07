package com.devsync.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuración del proveedor de IA. Los valores se pueden sobrescribir con
 * variables de entorno sin puntos (AI_PROVIDER, AI_API_KEY, ...) para no
 * romper el build de Railpack.
 */
@ConfigurationProperties(prefix = "devsync.ai")
public record AiProperties(
        String provider,
        String baseUrl,
        String apiKey,
        String embeddingModel,
        String chatModel,
        int topK,
        double minScore,
        int maxContextItems) {

    public AiProperties {
        provider = (provider == null || provider.isBlank()) ? "local" : provider;
        baseUrl = (baseUrl == null || baseUrl.isBlank()) ? "https://api.openai.com/v1" : baseUrl;
        apiKey = apiKey == null ? "" : apiKey;
        embeddingModel = (embeddingModel == null || embeddingModel.isBlank())
                ? "text-embedding-3-small"
                : embeddingModel;
        chatModel = (chatModel == null || chatModel.isBlank()) ? "gpt-4o-mini" : chatModel;
        topK = topK <= 0 ? 5 : topK;
        minScore = minScore <= 0 ? 0.2 : minScore;
        maxContextItems = maxContextItems <= 0 ? 100 : maxContextItems;
    }
}
