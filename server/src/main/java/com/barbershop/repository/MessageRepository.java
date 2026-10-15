package com.barbershop.repository;

import java.time.Instant;
import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.barbershop.model.Message;

public interface MessageRepository extends MongoRepository<Message, String> {

    List<Message> findAllByOrderByCreatedAtDesc();

    /** Removes messages received before {@code cutoff}; returns how many. */
    long deleteByCreatedAtBefore(Instant cutoff);
}
