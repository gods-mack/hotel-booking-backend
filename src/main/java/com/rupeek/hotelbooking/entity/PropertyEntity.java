package com.rupeek.hotelbooking.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "properties")
public class PropertyEntity {
    @Id
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private OwnerEntity owner;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String city;

    private String locality;

    @Column(nullable = false)
    private int stars;

    @ElementCollection
    @CollectionTable(name = "property_amenities", joinColumns = @JoinColumn(name = "property_id"))
    @Column(name = "amenity", nullable = false)
    private List<String> amenities = new ArrayList<>();

    @OneToMany(mappedBy = "property", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<RoomTypeEntity> roomTypes = new ArrayList<>();

    protected PropertyEntity() { }

    public PropertyEntity(String id, OwnerEntity owner, String name, String city, String locality,
                          int stars, List<String> amenities) {
        this.id = id;
        this.owner = owner;
        this.name = name;
        this.city = city;
        this.locality = locality;
        this.stars = stars;
        this.amenities = new ArrayList<>(amenities);
    }

    public void addRoomType(RoomTypeEntity roomType) {
        roomTypes.add(roomType);
        roomType.setProperty(this);
    }

    public String getId() { return id; }
    public OwnerEntity getOwner() { return owner; }
    public String getName() { return name; }
    public String getCity() { return city; }
    public String getLocality() { return locality; }
    public int getStars() { return stars; }
    public List<String> getAmenities() { return amenities; }
    public List<RoomTypeEntity> getRoomTypes() { return roomTypes; }
}
