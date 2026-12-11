package com.rupeek.hotelbooking.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "room_types", uniqueConstraints = @UniqueConstraint(columnNames = {"property_id", "code"}))
public class RoomTypeEntity {
    @Id
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "property_id", nullable = false)
    private PropertyEntity property;

    @Column(name = "code", nullable = false)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private int capacity;

    @Column(nullable = false)
    private int inventory;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal nightlyRate;

    @OneToMany(mappedBy = "roomType")
    private List<BookingEntity> bookings = new ArrayList<>();

    protected RoomTypeEntity() { }

    public RoomTypeEntity(String id, String code, String name, int capacity, int inventory, BigDecimal nightlyRate) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.capacity = capacity;
        this.inventory = inventory;
        this.nightlyRate = nightlyRate;
    }

    void setProperty(PropertyEntity property) { this.property = property; }
    public String getId() { return id; }
    public PropertyEntity getProperty() { return property; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public int getCapacity() { return capacity; }
    public int getInventory() { return inventory; }
    public BigDecimal getNightlyRate() { return nightlyRate; }
}
