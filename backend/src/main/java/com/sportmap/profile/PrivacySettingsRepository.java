package com.sportmap.profile;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 隱私設定 / Privacy settings.
 */
public interface PrivacySettingsRepository extends JpaRepository<PrivacySettings, Long> {
}
