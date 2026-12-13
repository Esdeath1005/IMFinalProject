package com.sportmap.gamification;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/** 稱號定義的存取介面 / Data access for title definitions */
public interface TitleRepository extends JpaRepository<Title, Long> {

    List<Title> findAllByOrderBySortOrderAsc();

    Optional<Title> findByCode(String code);
}
