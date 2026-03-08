package com.figai.catalog.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;

@Slf4j
@Service
public class AiSearchService {

    private final ChatClient chatClient;
    private final boolean aiEnabled;

    public AiSearchService(ObjectProvider<ChatClient.Builder> chatClientBuilderProvider,
            @Value("${spring.ai.openai.api-key:}") String apiKey) {
        this.aiEnabled = StringUtils.hasText(apiKey);

        if (!aiEnabled) {
            log.info("AI search is disabled because OPENROUTER_API_KEY is not configured.");
            this.chatClient = null;
            return;
        }

        ChatClient.Builder chatClientBuilder = chatClientBuilderProvider.getIfAvailable();
        if (chatClientBuilder == null) {
            log.warn("AI search is enabled, but no ChatClient.Builder is available. Falling back to keyword search.");
            this.chatClient = null;
            return;
        }

        this.chatClient = chatClientBuilder.build();
    }

    public record SearchFilters(String searchQuery, String category, String form, String certification, String process,
            String sourcing, BigDecimal maxPrice, Integer maxMoq) {
        public static SearchFilters empty() {
            return new SearchFilters(null, null, null, null, null, null, null, null);
        }

        public boolean isEmpty() {
            return !StringUtils.hasText(searchQuery)
                    && !StringUtils.hasText(category)
                    && !StringUtils.hasText(form)
                    && !StringUtils.hasText(certification)
                    && !StringUtils.hasText(process)
                    && !StringUtils.hasText(sourcing)
                    && maxPrice == null
                    && maxMoq == null;
        }
    }

    @RateLimiter(name = "searchAPI")
    @CircuitBreaker(name = "aiSearch", fallbackMethod = "fallbackSemanticSearch")
    public SearchFilters extractFilters(String query) {
        if (!aiEnabled || chatClient == null) {
            log.info("Skipping AI filter extraction because OpenRouter is not configured.");
            return SearchFilters.empty();
        }

        log.info("Calling Spring AI ChatClient to extract filters from query: {}", query);

        String systemPromptText = """
                You are a search assistant for a food ingredient catalog.
                Analyze the query and extract structural filters.

                1. 'searchQuery': Extract the core ingredient or product name (e.g., "Strawberry", "Beetroot", "Vegetables").
                   - ALWAYS use the SINGULAR form (e.g., "strawberry" NOT "strawberries").
                   - DO NOT ignore keywords just because they are also categories.
                   - IGNORE conversational filler like "i need", "please", "only".
                2. 'category': Map to EXACTLY one of: Fruits, Fruits & Berries, Tropical Fruits, Vegetables, Vegetables & Greens, Vegetables & Roots.
                   - If the query mentions "vegetables" generally, map to 'Vegetables'.
                   - If uncertain, favor the broader category.
                3. 'form', 'process', 'certification': Extract ONLY if explicitly mentioned.
                4. 'maxPrice', 'maxMoq': Extract numeric limits.
                5. 'sourcing': Extract specific locations.

                Return a JSON object with keys: "searchQuery", "category", "form", "certification", "process", "sourcing", "maxPrice", "maxMoq".
                Set missing or implied fields to null (unless they are explicitly requested).
                """;

        SearchFilters filters = chatClient.prompt()
                .system(systemPromptText)
                .user(query)
                .call()
                .entity(SearchFilters.class);

        if (filters == null) {
            log.info("AI search returned no structured filters for query: {}", query);
            return SearchFilters.empty();
        }

        log.info("AI filters extracted for query {}: {}", query, filters);
        return filters;
    }

    public SearchFilters fallbackSemanticSearch(String query, Throwable t) {
        log.error("AI Search circuit breaker triggered for query: {}. Reason: {}", query, t.getMessage());
        return SearchFilters.empty();
    }
}
