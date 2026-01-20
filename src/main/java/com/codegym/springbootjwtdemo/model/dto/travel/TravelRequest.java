package com.codegym.springbootjwtdemo.model.dto.travel;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor

public class TravelRequest {
    private String destination;
    private int days;
    private String budget;
    private String notes;
}