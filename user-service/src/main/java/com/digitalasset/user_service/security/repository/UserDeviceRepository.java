package com.digitalasset.user_service.security.repository;

import com.digitalasset.user_service.security.entity.UserDevice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserDeviceRepository extends JpaRepository<UserDevice, UUID> {
    Optional<UserDevice> findByDeviceHash(String deviceHash);
    List<UserDevice> findByUserId(String userId);
}
