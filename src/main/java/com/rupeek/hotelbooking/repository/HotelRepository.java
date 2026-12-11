package com.rupeek.hotelbooking.repository;
import com.rupeek.hotelbooking.domain.HotelModels.*;
import java.util.*;
public interface HotelRepository {
    void saveProperty(Property property);
    Optional<Property> property(String id);
    List<Property> properties();
    void saveOwner(OwnerGroup owner);
    Optional<OwnerGroup> owner(String id);
}
