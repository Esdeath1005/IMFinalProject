package com.sportmap.social;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.sportmap.checkin.CheckIn;
import com.sportmap.stats.CheckinRecord;

import jakarta.persistence.EntityManager;

/**
 * 排行榜與團體挑戰的資料來源：把兩種「已驗證」的運動合在一起。
 * 1. 第 3 份的真實打卡（checkins 資料表，verified = true）：有登入帳號的會員（例如「我」）在 App 上打卡就會算進來。
 * 2. 社群的運動紀錄（activity_records，verified = true）：示範好友的紀錄，以及「示範打卡」按鈕新增的紀錄。
 * 補登（verified = false）兩邊都不算。打卡沒有記錄距離，公里數用統計頁的 CheckinRecord.of（登山算來回）。
 *
 * The data behind the leaderboard and group challenges, merging two kinds of verified activity:
 * 1. share 3's real check-ins (checkins, verified = true) of members linked to an account, such as 我;
 * 2. social activity records (activity_records, verified = true): the demo friends and the demo check-in button.
 * Back-fills (verified = false) count in neither. Check-ins carry no distance, so CheckinRecord.of from the stats page
 * is used (hikes count the round trip).
 */
@Component
public class SocialActivities {

    /** 一筆已驗證的運動 / One verified activity */
    public record Activity(long memberId, long placeId, String county, double km, LocalDateTime at) {
    }

    private static final LocalDateTime EARLIEST = LocalDateTime.of(2000, 1, 1, 0, 0);
    private static final LocalDateTime LATEST = LocalDateTime.of(2100, 1, 1, 0, 0);

    private final ActivityRecordRepository recordRepository;
    private final EntityManager entityManager;

    public SocialActivities(ActivityRecordRepository recordRepository, EntityManager entityManager) {
        this.recordRepository = recordRepository;
        this.entityManager = entityManager;
    }

    /** 全部時間 / All time */
    public List<Activity> verified(Collection<Member> members) {
        return verified(members, EARLIEST, LATEST);
    }

    /** 一段時間內（from 含、to 不含），依時間排序 / Within [from, to), oldest first */
    public List<Activity> verified(Collection<Member> members, LocalDateTime from, LocalDateTime to) {
        List<Activity> result = new ArrayList<>();
        if (members.isEmpty()) {
            return result;
        }
        for (ActivityRecord r : recordRepository.verifiedBetween(members, from, to)) {
            result.add(new Activity(r.member.id, r.placeId, r.county, r.distanceKm, r.occurredAt));
        }

        // 有帳號的會員：加上第 3 份的真實打卡 / Members with an account: add share 3's real check-ins
        Map<Long, Member> byUser = new HashMap<>();
        members.stream().filter(m -> m.userId != null).forEach(m -> byUser.put(m.userId, m));
        if (!byUser.isEmpty()) {
            List<CheckIn> checkIns = entityManager.createQuery("""
                            select c from CheckIn c join fetch c.place
                            where c.verified = true and c.userId in :users
                              and c.checkedInAt >= :from and c.checkedInAt < :to
                            """, CheckIn.class)
                    .setParameter("users", byUser.keySet())
                    .setParameter("from", from)
                    .setParameter("to", to)
                    .getResultList();
            for (CheckIn c : checkIns) {
                // 公里數用統計頁同一套算法（登山算來回），兩邊數字才會一致
                // Same distance rule as the stats page (hikes count the round trip) so both agree
                double km = CheckinRecord.of(c.getId(), c.getUserId(), c.getPlace(), c.getCheckedInAt(), null, null,
                        null, true).distanceKm();
                result.add(new Activity(byUser.get(c.getUserId()).id, c.getPlace().getId(), c.getPlace().getCounty(),
                        km, c.getCheckedInAt()));
            }
        }
        result.sort(Comparator.comparing(Activity::at).thenComparing(Activity::placeId));
        return result;
    }
}
