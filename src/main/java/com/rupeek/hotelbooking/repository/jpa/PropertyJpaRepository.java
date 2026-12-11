package com.rupeek.hotelbooking.repository.jpa;
import com.rupeek.hotelbooking.entity.PropertyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
public interface PropertyJpaRepository extends JpaRepository<PropertyEntity, String> { }
