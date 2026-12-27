package com.sportmap.wish;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 願望資料表的存取介面，Spring 會依方法名稱自動產生查詢。
 * Data access for wishes; Spring builds each query from the method name.
 */
public interface WishRepository extends JpaRepository<Wish, Long> {

    List<Wish> findByUserId(Long userId);

    // 只找自己的 / Only the user's own
    Optional<Wish> findByIdAndUserId(Long id, Long userId);

    Optional<Wish> findByUserIdAndPlace_IdAndTargetYear(Long userId, Long placeId, int targetYear);

    void deleteByUserId(Long userId);
}
