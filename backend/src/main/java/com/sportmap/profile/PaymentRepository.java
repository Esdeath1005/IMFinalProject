package com.sportmap.profile;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 付款紀錄 / Payment records.
 */
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);
}
