package com.sportmap.goal;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/** 主題包 / Theme packs */
public interface ThemePackRepository extends JpaRepository<ThemePack, Long> {

    Optional<ThemePack> findByCode(String code);
}
