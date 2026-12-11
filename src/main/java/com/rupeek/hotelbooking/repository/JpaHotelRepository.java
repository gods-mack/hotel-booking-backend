package com.rupeek.hotelbooking.repository;

import com.rupeek.hotelbooking.domain.HotelModels.*;
import com.rupeek.hotelbooking.entity.*;
import com.rupeek.hotelbooking.repository.jpa.*;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Repository
@Primary
public class JpaHotelRepository implements HotelRepository {
    private final OwnerJpaRepository owners;
    private final PropertyJpaRepository properties;

    public JpaHotelRepository(OwnerJpaRepository owners, PropertyJpaRepository properties) {
        this.owners = owners;
        this.properties = properties;
    }

    @Override
    @Transactional
    public void saveProperty(Property property) {
        OwnerEntity owner = owners.findById(property.ownerId()).orElseThrow();
        PropertyEntity entity = new PropertyEntity(property.id(), owner, property.name(),
                property.location().city(), property.location().locality(), property.stars(),
                new ArrayList<>(property.amenities()));
        for (RoomType room : property.roomTypes()) {
            entity.addRoomType(new RoomTypeEntity(room.id(), room.id(), room.name(), room.capacity(),
                    room.inventory(), room.nightlyRate()));
        }
        properties.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Property> property(String id) {
        return properties.findById(id).map(JpaHotelRepository::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Property> properties() {
        return properties.findAll().stream().map(JpaHotelRepository::toDomain).toList();
    }

    @Override
    public void saveOwner(OwnerGroup owner) {
        owners.save(new OwnerEntity(owner.id(), owner.name()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<OwnerGroup> owner(String id) {
        return owners.findById(id).map(entity -> {
            List<String> propertyIds = properties.findAll().stream()
                    .filter(property -> property.getOwner().getId().equals(entity.getId()))
                    .map(PropertyEntity::getId)
                    .toList();
            return new OwnerGroup(entity.getId(), entity.getName(), propertyIds);
        });
    }

    private static Property toDomain(PropertyEntity entity) {
        List<RoomType> rooms = entity.getRoomTypes().stream()
                .map(room -> new RoomType(room.getCode(), room.getName(), room.getCapacity(),
                        room.getInventory(), room.getNightlyRate()))
                .toList();
        return new Property(entity.getId(), entity.getOwner().getId(), entity.getName(),
                new Location(entity.getCity(), entity.getLocality()), entity.getStars(),
                Set.copyOf(entity.getAmenities()), rooms);
    }
}
