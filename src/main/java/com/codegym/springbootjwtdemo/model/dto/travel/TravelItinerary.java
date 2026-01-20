package com.codegym.springbootjwtdemo.model.dto.travel;

import lombok.Data;
import java.util.List;

@Data
public class TravelItinerary {
    private String destination;
    private int totalDays;
    private List<DayItinerary> itinerary;

    @Data
    public static class DayItinerary {
        private int day;
        private List<Activity> activities;
    }

    @Data
    public static class Activity {
        private String time;
        private String activity;
        private double lat;
        private double lng;
        private double estimatedCost;
        private String reason;
    }
}