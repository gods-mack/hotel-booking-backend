package com.rupeek.hotelbooking.repository.jpa;
import com.rupeek.hotelbooking.entity.OwnerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
public interface OwnerJpaRepository extends JpaRepository<OwnerEntity, String> { }
