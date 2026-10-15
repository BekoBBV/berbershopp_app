package com.barbershop.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.barbershop.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;

/** The booking flow through real HTTP requests, the way the frontend will call it. */
@AutoConfigureMockMvc
class BookingApiTest extends IntegrationTest {

    @Autowired
    MockMvc mvc;

    @Test
    void bookLookUpAndCancel() throws Exception {
        String serviceId = service("Street Cut").getId();

        mvc.perform(get("/api/availability").param("serviceId", serviceId).param("date", TUESDAY.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.barberId").doesNotExist())
                .andExpect(jsonPath("$.slots[0].time").value("10:00"))
                .andExpect(jsonPath("$.slots[0].freeBarbers").value(3));

        String created = mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content("""
                {"serviceId":"%s","date":"%s","time":"10:00","customerName":"Ivan","phone":"0888 123 456"}
                """.formatted(serviceId, TUESDAY)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").isString())
                .andExpect(jsonPath("$.time").value("10:00"))
                .andExpect(jsonPath("$.price").value(28.0))
                .andReturn().getResponse().getContentAsString();
        String code = JsonPath.read(created, "$.code");

        mvc.perform(post("/api/bookings/lookup").contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"%s\",\"phone\":\"+359888123456\"}".formatted(code)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerName").value("Ivan"))
                .andExpect(jsonPath("$.cancellable").value(true));

        mvc.perform(post("/api/bookings/cancel").contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"%s\",\"phone\":\"0888123456\"}".formatted(code)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void invalidRequestListsTheBadFields() throws Exception {
        mvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content("""
                {"serviceId":"x","date":"%s","time":"10:00","customerName":"","phone":"","email":"not-an-email"}
                """.formatted(TUESDAY)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.customerName").exists())
                .andExpect(jsonPath("$.errors.phone").exists())
                .andExpect(jsonPath("$.errors.email").exists());
    }

    @Test
    void unknownServiceIs404() throws Exception {
        mvc.perform(get("/api/availability").param("serviceId", "nope").param("date", TUESDAY.toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Service not found"));
    }
}
