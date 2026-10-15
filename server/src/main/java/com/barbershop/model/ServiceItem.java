package com.barbershop.model;

import java.math.BigDecimal;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A service the shop offers, e.g. "Skin Fade".
 * Named ServiceItem so it does not clash with Spring's @Service annotation.
 */
@Document("services")
public class ServiceItem {

    @Id
    private String id;
    private String name;
    private String description;
    private int durationMin;
    private BigDecimal price;
    /** Card colour used by the frontend, e.g. "#2EC4B6". */
    private String color;
    private int sortOrder;
    private boolean active = true;

    public ServiceItem() {
    }

    public ServiceItem(String name, String description, int durationMin, BigDecimal price, String color, int sortOrder) {
        this.name = name;
        this.description = description;
        this.durationMin = durationMin;
        this.price = price;
        this.color = color;
        this.sortOrder = sortOrder;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public int getDurationMin() { return durationMin; }
    public void setDurationMin(int durationMin) { this.durationMin = durationMin; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }

    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
