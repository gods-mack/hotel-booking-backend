package com.rupeek.hotelbooking.repository.jpa;
import com.rupeek.hotelbooking.domain.HotelModels.BookingStatus;
import com.rupeek.hotelbooking.entity.BookingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;
public interface BookingJpaRepository extends JpaRepository<BookingEntity, String> {
    @Query("select count(b) from BookingEntity b where b.roomType.id = :roomTypeId " +
           "and b.status <> :cancelled and b.checkIn < :checkOut and b.checkOut > :checkIn")
    long countOverlapping(@Param("roomTypeId") String roomTypeId,
                          @Param("checkIn") LocalDate checkIn,
                          @Param("checkOut") LocalDate checkOut,
                          @Param("cancelled") BookingStatus cancelled);
}
