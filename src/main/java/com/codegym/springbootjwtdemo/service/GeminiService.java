package com.codegym.springbootjwtdemo.service;

import com.codegym.springbootjwtdemo.model.dto.gemini.GeminiRequest;
import com.codegym.springbootjwtdemo.model.dto.gemini.GeminiResponse;
import com.codegym.springbootjwtdemo.model.dto.travel.TravelItinerary;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.util.List;

@Service
public class GeminiService {

    private static final Logger log = LoggerFactory.getLogger(GeminiService.class);

    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    @Value("${gemini.api.key}")
    private String apiKey;

    @Value("${gemini.api.base-url}")
    private String baseUrl;

    @Value("${gemini.api.model}")
    private String model;

    @Value("${gemini.api.timeout:30000}")
    private int timeout;

    public GeminiService(WebClient.Builder webClientBuilder, ObjectMapper objectMapper) {
        this.webClient = webClientBuilder
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(10 * 1024 * 1024))
                .build();
        this.objectMapper = objectMapper;
    }

    public TravelItinerary generateTravelItinerary(String destination, int days, String budget, String notes) {
        String url = "";
        try {
            String prompt = createOptimizedPrompt(destination, days, budget, notes);

            GeminiRequest.Part part = new GeminiRequest.Part(prompt);
            GeminiRequest.Content content = new GeminiRequest.Content(List.of(part));

            GeminiRequest.GenerationConfig config = new GeminiRequest.GenerationConfig(
                    0.7, 40, 0.95, 8192, "application/json"
            );

            GeminiRequest request = new GeminiRequest(List.of(content), config);

            url = String.format("%s/%s:generateContent?key=%s", baseUrl, model, apiKey);

            log.info("=== CALLING GEMINI API ===");
            log.info("URL: {}", url.replace(apiKey, "***"));
            log.info("Model: {}", model);
            log.info("Prompt length: {} chars", prompt.length());

            GeminiResponse response = webClient.post()
                    .uri(url)
                    .header("Content-Type", "application/json")
                    .bodyValue(request)
                    .retrieve()
                    .onStatus(
                            status -> status.equals(HttpStatus.UNAUTHORIZED),
                            clientResponse -> clientResponse.bodyToMono(String.class)
                                    .map(body -> {
                                        log.error("❌ 401 UNAUTHORIZED - API Key invalid! Response: {}", body);
                                        return new RuntimeException("API Key không hợp lệ: " + body);
                                    })
                    )
                    .onStatus(
                            status -> status.equals(HttpStatus.FORBIDDEN),
                            clientResponse -> clientResponse.bodyToMono(String.class)
                                    .map(body -> {
                                        log.error("❌ 403 FORBIDDEN - API blocked! Response: {}", body);
                                        return new RuntimeException("API bị chặn: " + body);
                                    })
                    )
                    .onStatus(
                            status -> status.equals(HttpStatus.NOT_FOUND),
                            clientResponse -> clientResponse.bodyToMono(String.class)
                                    .map(body -> {
                                        log.error("❌ 404 NOT FOUND - Model not found! Response: {}", body);
                                        return new RuntimeException("Model không tồn tại: " + body);
                                    })
                    )
                    .onStatus(
                            status -> status.is4xxClientError() || status.is5xxServerError(),
                            clientResponse -> clientResponse.bodyToMono(String.class)
                                    .map(body -> {
                                        log.error("❌ HTTP {} - Error: {}", clientResponse.statusCode(), body);
                                        return new RuntimeException("Gemini API Error " + clientResponse.statusCode() + ": " + body);
                                    })
                    )
                    .bodyToMono(GeminiResponse.class)
                    .timeout(Duration.ofMillis(timeout))
                    .doOnError(error -> log.error("❌ Request failed: {}", error.getMessage()))
                    .block();

            log.info("✅ Received response from Gemini");
            return parseResponse(response);

        } catch (WebClientResponseException e) {
            log.error("❌ WebClient Error - Status: {}, Body: {}", e.getStatusCode(), e.getResponseBodyAsString());
            log.error("❌ URL was: {}", url.replace(apiKey, "***"));
            throw new RuntimeException("Lỗi HTTP " + e.getStatusCode() + ": " + e.getResponseBodyAsString());

        } catch (Exception e) {
            log.error("❌ Unexpected error: ", e);
            log.error("❌ URL was: {}", url.replace(apiKey, "***"));
            throw new RuntimeException("Lỗi khi tạo lịch trình: " + e.getMessage(), e);
        }
    }

    private String createOptimizedPrompt(String destination, int days, String budget, String notes) {
        return String.format("""
                Bạn là chuyên gia lập kế hoạch du lịch chuyên nghiệp.
                
                YÊU CẦU:
                - Điểm đến: %s
                - Số ngày: %d ngày
                - Ngân sách: %s
                - Ghi chú thêm: %s
                
                Hãy tạo lịch trình du lịch CHI TIẾT với tọa độ GPS CHÍNH XÁC của các địa điểm nổi tiếng.
                
                QUY TẮC BẮT BUỘC:
                1. Mỗi ngày có 4-6 hoạt động (sáng, trưa, chiều, tối)
                2. Thời gian hợp lý: 08:00, 10:00, 12:00, 14:00, 17:00, 19:00
                3. Tọa độ GPS PHẢI chính xác với địa điểm thực tế
                4. Chi phí ước tính phù hợp với ngân sách (VNĐ)
                5. Giải thích ngắn gọn lý do chọn địa điểm
                
                Trả về ĐÚNG định dạng JSON sau (KHÔNG thêm text, markdown hay giải thích):
                {
                  "destination": "%s",
                  "totalDays": %d,
                  "itinerary": [
                    {
                      "day": 1,
                      "activities": [
                        {
                          "time": "08:00",
                          "activity": "Tên địa điểm cụ thể",
                          "lat": 16.0544,
                          "lng": 108.2022,
                          "estimatedCost": 50000,
                          "reason": "Lý do chọn địa điểm này"
                        }
                      ]
                    }
                  ]
                }
                """, destination, days, budget, notes != null ? notes : "Không có", destination, days);
    }

    private TravelItinerary parseResponse(GeminiResponse response) throws Exception {
        if (response == null ||
                response.getCandidates() == null ||
                response.getCandidates().isEmpty()) {
            log.error("❌ Empty response from Gemini");
            throw new RuntimeException("Không nhận được phản hồi từ Gemini");
        }

        String jsonText = response.getCandidates().get(0)
                .getContent()
                .getParts()
                .get(0)
                .getText();

        jsonText = jsonText.replaceAll("```json\\s*", "")
                .replaceAll("```\\s*", "")
                .trim();

        log.info("📝 JSON response preview: {}...", jsonText.substring(0, Math.min(200, jsonText.length())));

        return objectMapper.readValue(jsonText, TravelItinerary.class);
    }
}