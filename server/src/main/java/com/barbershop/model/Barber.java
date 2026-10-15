package com.barbershop.model;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("barbers")
public class Barber {

    @Id
    private String id;
    private String name;
    private String nickname;
    private String bio;
    private String photoUrl;
    private int sortOrder;
    private boolean active = true;
    private List<WorkingHours> weeklyHours = new ArrayList<>();
    private List<DayException> exceptions = new ArrayList<>();

    public Barber() {
    }

    public Barber(String name, String nickname, String bio, String photoUrl, int sortOrder) {
        this.name = name;
        this.nickname = nickname;
        this.bio = bio;
        this.photoUrl = photoUrl;
        this.sortOrder = sortOrder;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }

    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }

    public String getPhotoUrl() { return photoUrl; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }

    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public List<WorkingHours> getWeeklyHours() { return weeklyHours; }
    public void setWeeklyHours(List<WorkingHours> weeklyHours) { this.weeklyHours = weeklyHours; }

    public List<DayException> getExceptions() { return exceptions; }
    public void setExceptions(List<DayException> exceptions) { this.exceptions = exceptions; }
}
