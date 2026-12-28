package com.tickethub.service;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.tickethub.dto.SuggestRequest;
import com.tickethub.dto.SuggestionDto;
import com.tickethub.entity.TicketPriority;

@Service
public class SuggestionService {

    private static final Logger log = LoggerFactory.getLogger(SuggestionService.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(2);

    private final RestClient restClient;

    public SuggestionService(@Value("${ml.url}") String mlUrl) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(TIMEOUT);
        this.restClient = RestClient.builder().baseUrl(mlUrl).requestFactory(factory).build();
    }

    public SuggestionDto suggest(SuggestRequest request) {
        String description = request.description() == null ? "" : request.description();
        try {
            MlSuggestion result = restClient.post()
                    .uri("/suggest")
                    .body(Map.of("title", request.title(), "description", description))
                    .retrieve()
                    .body(MlSuggestion.class);
            return new SuggestionDto(result.priority(), result.confidence(), result.topWords(), result.modelVersion(), null);
        } catch (RestClientException e) {
            log.warn("Priority suggestion unavailable: {}", e.getMessage());
            return SuggestionDto.unavailable();
        }
    }

    record MlSuggestion(
            TicketPriority priority,
            double confidence,
            @JsonProperty("top_words") List<String> topWords,
            @JsonProperty("model_version") String modelVersion) {
    }
}
