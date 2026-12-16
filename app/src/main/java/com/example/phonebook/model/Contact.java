package com.example.phonebook.model;

import java.util.ArrayList;
import java.util.List;

public class Contact {

    private long id;
    private String name;
    private String phone;
    private String email;
    private boolean favorite;
    private String note;
    private List<String> additionalPhones;

    public Contact(long id, String name, String phone, String email, boolean favorite) {
        this(id, name, phone, email, favorite, null, null);
    }

    public Contact(
            long id,
            String name,
            String phone,
            String email,
            boolean favorite,
            String note,
            List<String> additionalPhones
    ) {
        this.id = id;
        this.name = name;
        this.phone = phone;
        this.email = email;
        this.favorite = favorite;
        this.note = note;
        this.additionalPhones = additionalPhones == null
                ? new ArrayList<>()
                : new ArrayList<>(additionalPhones);
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public boolean isFavorite() {
        return favorite;
    }

    public void setFavorite(boolean favorite) {
        this.favorite = favorite;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public List<String> getAdditionalPhones() {
        return new ArrayList<>(additionalPhones);
    }

    public void setAdditionalPhones(List<String> additionalPhones) {
        this.additionalPhones = additionalPhones == null
                ? new ArrayList<>()
                : new ArrayList<>(additionalPhones);
    }
}
