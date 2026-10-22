package com.barbershop.model;

public enum Role {
    /** The owner: sees and manages everything. */
    ADMIN,
    /** A barber: sees and manages only their own appointments and hours. */
    BARBER,
    /** A customer with an account: books with their details filled in and sees their own bookings. */
    USER
}
