package com.sportmap.profile;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 偏好設定 / Preferences.
 */
public interface UserPreferencesRepository extends JpaRepository<UserPreferences, Long> {
}
