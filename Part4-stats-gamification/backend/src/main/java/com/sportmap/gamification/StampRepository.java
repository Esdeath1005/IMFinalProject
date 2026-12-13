package com.sportmap.gamification;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/** 集章的存取介面 / Data access for stamps */
public interface StampRepository extends JpaRepository<Stamp, Long> {

    List<Stamp> findByUserId(Long userId);
}
