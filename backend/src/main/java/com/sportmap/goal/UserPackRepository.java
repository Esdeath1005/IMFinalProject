package com.sportmap.goal;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/** 誰開始了哪些主題包 / Who started which packs */
public interface UserPackRepository extends JpaRepository<UserPack, Long> {

    List<UserPack> findByUserId(Long userId);

    Optional<UserPack> findByUserIdAndPack_Code(Long userId, String code);
}
