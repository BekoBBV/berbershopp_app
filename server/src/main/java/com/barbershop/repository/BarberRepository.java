package com.barbershop.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.barbershop.model.Barber;

public interface BarberRepository extends MongoRepository<Barber, String> {

    List<Barber> findByActiveTrueOrderBySortOrderAsc();
}
