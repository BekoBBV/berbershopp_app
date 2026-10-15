package com.barbershop.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.barbershop.dto.ReviewDto;
import com.barbershop.dto.ReviewSummaryDto;
import com.barbershop.repository.ReviewRepository;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/reviews")
@Tag(name = "Reviews", description = "Customer reviews (public)")
public class ReviewController {

    private final ReviewRepository reviews;

    public ReviewController(ReviewRepository reviews) {
        this.reviews = reviews;
    }

    @GetMapping
    @Operation(summary = "Approved reviews, newest first, with the average rating")
    public ReviewSummaryDto list() {
        List<ReviewDto> approved = reviews.findByApprovedTrueOrderByCreatedAtDesc().stream().map(ReviewDto::from).toList();
        double average = approved.stream().mapToInt(ReviewDto::rating).average().orElse(0);
        // One decimal place, e.g. 4.7
        return new ReviewSummaryDto(Math.round(average * 10) / 10.0, approved.size(), approved);
    }
}
