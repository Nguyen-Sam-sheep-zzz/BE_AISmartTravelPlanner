package com.codegym.springbootjwtdemo.controller;

import com.codegym.springbootjwtdemo.model.dto.travel.TravelItinerary;
import com.codegym.springbootjwtdemo.model.dto.travel.TravelRequest;
import com.codegym.springbootjwtdemo.service.GeminiService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/travel")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class TravelController {

    private static final Logger log = LoggerFactory.getLogger(TravelController.class);

    private final GeminiService geminiService;

    @PostMapping("/generate")
    public ResponseEntity<?> generateItinerary(@RequestBody TravelRequest request) {
        try {
            log.info("Nhận yêu cầu tạo lịch trình: {}", request);

            // Validate input
            if (request.getDestination() == null || request.getDestination().trim().isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(createErrorResponse("Vui lòng nhập điểm đến"));
            }

            if (request.getDays() < 1 || request.getDays() > 30) {
                return ResponseEntity.badRequest()
                        .body(createErrorResponse("Số ngày phải từ 1 đến 30"));
            }

            TravelItinerary itinerary = geminiService.generateTravelItinerary(
                    request.getDestination(),
                    request.getDays(),
                    request.getBudget() != null ? request.getBudget() : "Trung bình",
                    request.getNotes()
            );

            return ResponseEntity.ok(itinerary);

        } catch (Exception e) {
            log.error("Lỗi khi tạo lịch trình: ", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(createErrorResponse("Lỗi hệ thống: " + e.getMessage()));
        }
    }

    @GetMapping("/generate")
    public ResponseEntity<?> generateItineraryGet(
            @RequestParam String destination,
            @RequestParam int days,
            @RequestParam(defaultValue = "Trung bình") String budget,
            @RequestParam(required = false) String notes) {

        TravelRequest request = new TravelRequest(destination, days, budget, notes);
        return generateItinerary(request);
    }

    private Map<String, String> createErrorResponse(String message) {
        Map<String, String> error = new HashMap<>();
        error.put("error", message);
        return error;
    }
}