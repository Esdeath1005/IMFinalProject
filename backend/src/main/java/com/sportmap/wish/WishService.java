package com.sportmap.wish;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.checkin.CheckIn;
import com.sportmap.checkin.CheckInMethod;
import com.sportmap.checkin.CheckInRepository;
import com.sportmap.common.ApiException;
import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;
import com.sportmap.wish.WishDtos.CreateRequest;
import com.sportmap.wish.WishDtos.UpdateRequest;
import com.sportmap.wish.WishDtos.WishView;
import com.sportmap.wish.WishDtos.YearView;

/**
 * 願望清單的規則 / Wish list rules.
 *
 * - 實現：加入願望之後，第一次到同一個地點打卡就算，補登也算。每次讀取清單時檢查並存起來。
 *   只看 checkins 表裡真的打卡，不看示範歷史打卡，不然一加入就變成已實現。
 *   Fulfilled by the first check-in at the same place after the wish was added, backfills included. Checked and
 *   saved on every read. Only real rows in checkins count, never the demo history, which would fulfill it at once.
 * - 達成率：那一年已實現的願望 ÷ 那一年全部的願望，四捨五入到整數。
 *   Rate: fulfilled wishes of the year / all wishes of the year, rounded.
 */
@Service
public class WishService {

    private static final ZoneId TAIPEI = ZoneId.of("Asia/Taipei");

    private final WishRepository wishRepository;
    private final CheckInRepository checkInRepository;
    private final PlaceRepository placeRepository;

    public WishService(WishRepository wishRepository, CheckInRepository checkInRepository,
                       PlaceRepository placeRepository) {
        this.wishRepository = wishRepository;
        this.checkInRepository = checkInRepository;
        this.placeRepository = placeRepository;
    }

    /** 某一年的願望與達成率；year 是 null 時用今年 / One year's wishes and rate; the current year when null */
    @Transactional
    public YearView year(long userId, Integer year) {
        LocalDate today = LocalDate.now(TAIPEI);
        int shownYear = year == null ? today.getYear() : year;

        List<Wish> all = wishRepository.findByUserId(userId);
        Map<Long, CheckIn> checkIns = refresh(userId, all);

        List<Wish> mine = ofYear(all, shownYear);
        List<Wish> before = ofYear(all, shownYear - 1);
        List<WishView> views = mine.stream()
                // 依月份排，還沒排月份的放最後 / By month, wishes without a month last
                .sorted(Comparator.comparing(Wish::getTargetMonth, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Wish::getId))
                .map(w -> view(w, checkIns, today))
                .toList();
        return new YearView(shownYear, mine.size(), fulfilledCount(mine), ratePercent(mine),
                before.isEmpty() ? null : ratePercent(before), views);
    }

    @Transactional
    public WishView create(long userId, CreateRequest req) {
        Place place = placeRepository.findById(req.placeId())
                .orElseThrow(() -> ApiException.notFound("PLACE_NOT_FOUND", "找不到這個地點"));
        requireNotPast(req.targetYear(), req.targetMonth());
        requireNotTaken(userId, place, req.targetYear(), null);
        Wish wish = save(new Wish(userId, place, req.targetYear(), req.targetMonth(), clean(req.note()),
                LocalDateTime.now(TAIPEI)));
        return view(wish, Map.of(), LocalDate.now(TAIPEI));
    }

    @Transactional
    public WishView update(long userId, long id, UpdateRequest req) {
        Wish wish = findMine(userId, id);
        // 先看是不是已經實現了 / First see whether it has come true
        Map<Long, CheckIn> checkIns = refresh(userId, List.of(wish));
        boolean moved = wish.getTargetYear() != req.targetYear()
                || !Objects.equals(wish.getTargetMonth(), req.targetMonth());
        // 只改備註時不檢查日期，過期的願望也能改備註 / Changing only the note skips the date rules, so overdue wishes stay editable
        if (moved) {
            if (wish.isFulfilled()) {
                throw ApiException.conflict("WISH_FULFILLED", "已經實現的願望不能改時間");
            }
            requireNotPast(req.targetYear(), req.targetMonth());
            requireNotTaken(userId, wish.getPlace(), req.targetYear(), wish.getId());
        }
        wish.update(req.targetYear(), req.targetMonth(), clean(req.note()));
        return view(save(wish), checkIns, LocalDate.now(TAIPEI));
    }

    @Transactional
    public void delete(long userId, long id) {
        wishRepository.delete(findMine(userId, id));
    }

    // 更新每個願望有沒有實現，回傳「打卡 id → 打卡」/ Refresh which wishes came true; returns check-ins by id
    private Map<Long, CheckIn> refresh(long userId, List<Wish> wishes) {
        Map<Long, CheckIn> byId = new HashMap<>();
        if (wishes.isEmpty()) {
            return byId;
        }
        List<CheckIn> checkIns = checkInRepository.findByUserIdOrderByCheckedInAtDesc(userId);
        checkIns.forEach(c -> byId.put(c.getId(), c));
        for (Wish wish : wishes) {
            // 那次打卡被刪掉了，願望變回還沒去 / Its check-in was deleted, so the wish is open again
            if (wish.isFulfilled() && !byId.containsKey(wish.getFulfilledCheckInId())) {
                wish.reopen();
            }
            if (!wish.isFulfilled()) {
                checkIns.stream()
                        .filter(c -> c.getPlace().getId().equals(wish.getPlace().getId()))
                        .filter(c -> isAfterWish(c, wish))
                        .min(Comparator.comparing(CheckIn::getCheckedInAt).thenComparing(CheckIn::getId))
                        .ifPresent(wish::fulfill);
            }
        }
        return byId;
    }

    /**
     * 這次打卡是在加入願望之後嗎？要「之後才送出」而且「之後才去」，所以加入願望後補登以前的造訪不算。
     * 手動補登過去的日期時只有日期（時間固定中午），所以只比日期。
     *
     * Did this check-in happen after the wish was added? It must be both sent and visited afterwards, so backfilling
     * an older visit does not count. A manual backfill only knows its date (the time is always noon), so compare dates.
     */
    private static boolean isAfterWish(CheckIn c, Wish wish) {
        LocalDateTime wished = wish.getCreatedAt();
        if (c.getCreatedAt().isBefore(wished)) {
            return false;
        }
        return c.getMethod() == CheckInMethod.MANUAL
                ? !c.getCheckedInAt().toLocalDate().isBefore(wished.toLocalDate())
                : !c.getCheckedInAt().isBefore(wished);
    }

    private void requireNotPast(int year, Integer month) {
        if (Wish.isPast(year, month, LocalDate.now(TAIPEI))) {
            throw ApiException.badRequest("WISH_IN_PAST", "不能選已經過去的時間");
        }
    }

    private void requireNotTaken(long userId, Place place, int year, Long exceptId) {
        wishRepository.findByUserIdAndPlace_IdAndTargetYear(userId, place.getId(), year)
                .filter(other -> !other.getId().equals(exceptId))
                .ifPresent(other -> {
                    throw alreadyExists(place, year);
                });
    }

    // 兩個請求同時加入同一個願望時，由資料表的唯一限制擋下 / The unique key catches two identical requests at once
    private Wish save(Wish wish) {
        try {
            return wishRepository.saveAndFlush(wish);
        } catch (DataIntegrityViolationException e) {
            throw alreadyExists(wish.getPlace(), wish.getTargetYear());
        }
    }

    private static ApiException alreadyExists(Place place, int year) {
        return ApiException.conflict("WISH_EXISTS", year + " 年的願望已經有「" + place.getName() + "」了");
    }

    // 別人的和不存在的都回 404 / Someone else's and missing ones both answer 404
    private Wish findMine(long userId, long id) {
        return wishRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> ApiException.notFound("WISH_NOT_FOUND", "找不到這個願望"));
    }

    private static WishView view(Wish wish, Map<Long, CheckIn> checkIns, LocalDate today) {
        return WishView.of(wish, wish.isFulfilled() ? checkIns.get(wish.getFulfilledCheckInId()) : null, today);
    }

    private static List<Wish> ofYear(List<Wish> wishes, int year) {
        return wishes.stream().filter(w -> w.getTargetYear() == year).toList();
    }

    private static int fulfilledCount(List<Wish> wishes) {
        return (int) wishes.stream().filter(Wish::isFulfilled).count();
    }

    private static int ratePercent(List<Wish> wishes) {
        return wishes.isEmpty() ? 0 : (int) Math.round(fulfilledCount(wishes) * 100.0 / wishes.size());
    }

    // 去掉前後空白，空字串存成 null / Trim; store blanks as null
    private static String clean(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
