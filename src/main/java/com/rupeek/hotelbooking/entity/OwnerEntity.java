package com.rupeek.hotelbooking.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Column;

@Entity
@Table(name = "owners")
public class OwnerEntity {
    @Id
    private String id;

    @Column(nullable = false)
    private String name;

    protected OwnerEntity() { }

    public OwnerEntity(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public String getId() { return id; }
    public String getName() { return name; }
}
