package com.sportmap.wish;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.sportmap.checkin.CheckIn;
import com.sportmap.checkin.CheckInMethod;
import com.sportmap.place.SportType;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 願望清單 API 的輸入與輸出格式 / Request and response shapes of the wish list API.
 */
public final class WishDtos {

    private WishDtos() {
    }

    /** 新增願望；targetMonth 可以是 null（還沒排月份）/ New wish; targetMonth may be null (no month yet) */
    public record CreateRequest(
            @NotNull(message = "請選地點") Long placeId,
            @NotNull(message = "請選年份") @Min(value = 2000, message = "年份不正確") @Max(value = 2100, message = "年份不正確") Integer targetYear,
            @Min(value = 1, message = "月份要在 1～12") @Max(value = 12, message = "月份要在 1～12") Integer targetMonth,
            @Size(max = 200, message = "備註最多 200 字") String note) {
    }

    /** 修改願望：三個欄位都要送，沒送的月份和備註會變成空的 / Update: send all three; a missing month or note is cleared */
    public record UpdateRequest(
            @NotNull(message = "請選年份") @Min(value = 2000, message = "年份不正確") @Max(value = 2100, message = "年份不正確") Integer targetYear,
            @Min(value = 1, message = "月份要在 1～12") @Max(value = 12, message = "月份要在 1～12") Integer targetMonth,
            @Size(max = 200, message = "備註最多 200 字") String note) {
    }

    /**
     * 一個願望。fulfilledAt、verified、method、fulfilledCheckInId 在還沒實現時是 null；
     * verified = false 代表用補登實現，畫面要顯示「補登」。
     * One wish. The fulfilled fields are null until it comes true; verified = false means a backfill
     * fulfilled it, which the screen must label 補登.
     */
    public record WishView(Long id, Long placeId, String placeName, String county, SportType sport,
                           int targetYear, Integer targetMonth, String note,
                           LocalDateTime fulfilledAt, Boolean verified, CheckInMethod method, Long fulfilledCheckInId,
                           boolean overdue) {

        static WishView of(Wish w, CheckIn fulfilledBy, LocalDate today) {
            return new WishView(w.getId(), w.getPlace().getId(), w.getPlace().getName(), w.getPlace().getCounty(),
                    w.getPlace().getSportType(), w.getTargetYear(), w.getTargetMonth(), w.getNote(),
                    w.getFulfilledAt(),
                    fulfilledBy == null ? null : fulfilledBy.isVerified(),
                    fulfilledBy == null ? null : fulfilledBy.getMethod(),
                    w.getFulfilledCheckInId(), w.isOverdue(today));
        }
    }

    /**
     * 一整年的願望。lastYearRatePercent 是 null 代表前一年沒有願望，畫面就不顯示比較。
     * A year of wishes. lastYearRatePercent is null when last year had none, so the screen shows no comparison.
     */
    public record YearView(int year, int total, int fulfilled, int ratePercent, Integer lastYearRatePercent,
                           List<WishView> wishes) {
    }
}
