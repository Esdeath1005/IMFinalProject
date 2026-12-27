package com.sportmap.postcard;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 明信片資料表的存取介面 / Data access for postcards.
 */
interface PostcardRepository extends JpaRepository<Postcard, Long> {

    List<Postcard> findByRecipientUserIdOrderBySentAtDescIdDesc(Long userId);

    List<Postcard> findBySenderUserIdOrderBySentAtDescIdDesc(Long userId);

    // 同一次打卡寄過的，用來擋重複送出 / Sent from the same check-in, to catch repeated sends
    List<Postcard> findByCheckInId(Long checkInId);

    // 寄出或收到、而且已送達的（匯出照片用）/ Sent or received and already delivered (for exporting photos)
    @Query("select p from Postcard p where p.deliveredAt is not null"
            + " and (p.senderUserId = :userId or p.recipientUserId = :userId)")
    List<Postcard> findVisibleTo(@Param("userId") Long userId);

    // 時間到了還沒送達的 / Past their date but not delivered yet
    @Query("select p from Postcard p where p.deliveredAt is null and p.deliverAt <= :now"
            + " and (:userId is null or p.recipientUserId = :userId)")
    List<Postcard> findDue(@Param("now") LocalDateTime now, @Param("userId") Long userId);

    // 等「下次回到這裡」的 / Waiting for the next visit
    @Query("select p from Postcard p where p.deliveredAt is null"
            + " and p.deliverAfter = com.sportmap.postcard.DeliverAfter.NEXT_VISIT"
            + " and (:userId is null or p.recipientUserId = :userId)")
    List<Postcard> findWaitingForVisit(@Param("userId") Long userId);

    // 這段時間在這個地點有沒有已驗證的打卡 / Whether there is a verified check-in at the place in this period
    @Query("select count(c) > 0 from CheckIn c where c.userId = :userId and c.place.id = :placeId"
            + " and c.verified = true and c.checkedInAt >= :from and c.checkedInAt <= :to")
    boolean visited(@Param("userId") Long userId, @Param("placeId") Long placeId,
                    @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    // 只有還沒送達時才更新，回傳 1 代表這次由我送達（排程和收件匣同時檢查也只送一次）
    // Updates only while undelivered; 1 means this call delivered it, so two checks at once still deliver only once
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Postcard p set p.deliveredAt = :now where p.id = :id and p.deliveredAt is null")
    int markDelivered(@Param("id") Long id, @Param("now") LocalDateTime now);

    // 原信被刪掉時，回信不再指向它 / When the original goes, replies stop pointing to it
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Postcard p set p.replyToId = null where p.replyToId in :ids")
    void detachReplies(@Param("ids") List<Long> ids);
}
