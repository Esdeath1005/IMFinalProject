package com.sportmap.profile;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 隱私區域 / Privacy zones.
 */
public interface PrivacyZoneRepository extends JpaRepository<PrivacyZone, Long> {

    List<PrivacyZone> findByUserIdOrderByIdAsc(Long userId);

    long countByUserId(Long userId);

    void deleteByUserId(Long userId);
}
