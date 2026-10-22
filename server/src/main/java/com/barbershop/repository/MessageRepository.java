package com.barbershop.repository;

import java.time.Instant;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.barbershop.model.Message;

public interface MessageRepository extends MongoRepository<Message, String> {

    /** How many messages this sender (see Message.senderKey) sent before (still kept, i.e. last 90 days). */
    long countBySenderKey(String senderKey);

    /** Removes messages received before {@code cutoff}; returns how many. */
    long deleteByCreatedAtBefore(Instant cutoff);
}
