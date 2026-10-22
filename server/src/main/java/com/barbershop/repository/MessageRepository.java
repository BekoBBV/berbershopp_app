package com.barbershop.repository;

import java.time.Instant;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.barbershop.model.Message;

public interface MessageRepository extends MongoRepository<Message, String> {

    /** How many messages this email address / phone number sent before (still kept, i.e. last 90 days). */
    long countByContactIgnoreCase(String contact);

    /** Removes messages received before {@code cutoff}; returns how many. */
    long deleteByCreatedAtBefore(Instant cutoff);
}
