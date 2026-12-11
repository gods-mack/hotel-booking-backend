package com.rupeek.hotelbooking.repository.jpa;
import com.rupeek.hotelbooking.entity.RoomTypeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.Optional;
public interface RoomTypeJpaRepository extends JpaRepository<RoomTypeEntity, String> {
    Optional<RoomTypeEntity> findByPropertyIdAndCode(String propertyId, String code);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select r from RoomTypeEntity r where r.property.id = :propertyId and r.code = :code")
    Optional<RoomTypeEntity> findForUpdate(String propertyId, String code);
}
