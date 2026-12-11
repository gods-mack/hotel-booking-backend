package com.rupeek.hotelbooking.repository;
import com.rupeek.hotelbooking.domain.HotelModels.Booking;
import java.util.*;
import java.time.LocalDate;
public interface BookingRepository {
    void save(Booking booking);
    Optional<Booking> find(String id);
    List<Booking> all();
    default boolean hasCapacity(String propertyId, String roomTypeId, LocalDate checkIn,
                                LocalDate checkOut, int inventory) { return true; }
    default boolean supportsDatabaseInventoryLock() { return false; }
}
