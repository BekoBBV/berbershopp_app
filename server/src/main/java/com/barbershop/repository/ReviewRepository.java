package com.barbershop.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.barbershop.model.Review;

public interface ReviewRepository extends MongoRepository<Review, String> {

    List<Review> findByApprovedTrueOrderByCreatedAtDesc();
}
