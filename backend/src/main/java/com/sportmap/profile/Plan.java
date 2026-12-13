package com.sportmap.profile;

import java.time.Period;
import java.util.List;

/**
 * 訂閱方案（金額新台幣，含稅）。打卡、足跡、徽章、排行榜等核心功能永遠免費，Pro 只加進階功能。
 * Subscription plans (NT$, tax included). Core features stay free; Pro only adds extras.
 */
public enum Plan {

    FREE("免費方案", 0, null, List.of(
            "打卡、足跡、徽章、排行榜全部免費",
            "1 個隱私區域",
            "照片壓縮上傳",
            "離線地圖 1 個縣市")),

    PRO_MONTHLY("Pro 月方案", 90, Period.ofMonths(1), PlanFeatures.PRO),

    // 年繳 890 元，約等於 10 個月的價錢 / NT$890 a year, about ten months' price
    PRO_YEARLY("Pro 年方案", 890, Period.ofYears(1), PlanFeatures.PRO);

    private final String displayName;
    private final int priceTwd;
    private final Period period;
    private final List<String> features;

    Plan(String displayName, int priceTwd, Period period, List<String> features) {
        this.displayName = displayName;
        this.priceTwd = priceTwd;
        this.period = period;
        this.features = features;
    }

    public String displayName() {
        return displayName;
    }

    public int priceTwd() {
        return priceTwd;
    }

    /** 計費週期，免費方案是 null / Billing period; null for the free plan */
    public Period period() {
        return period;
    }

    public List<String> features() {
        return features;
    }

    public boolean isPro() {
        return this != FREE;
    }

    /** 方案能用的額度 / What a plan allows */
    public record Entitlements(int privacyZoneLimit, boolean originalPhotoUpload, int offlineMapCounties,
                               boolean advancedStats, boolean yearReviewExport, boolean proBadgeFrame) {
    }

    public Entitlements entitlements() {
        return isPro()
                ? new Entitlements(5, true, 22, true, true, true)
                : new Entitlements(1, false, 1, false, false, false);
    }

    /** Pro 功能清單（放在內部類別，讓兩個 Pro 方案共用）/ Pro feature list shared by both Pro plans */
    private static final class PlanFeatures {
        static final List<String> PRO = List.of(
                "免費方案的全部功能",
                "原圖上傳，保留照片畫質",
                "5 個隱私區域",
                "離線地圖全台 22 縣市",
                "進階統計：年度對比、配速與爬升趨勢",
                "年度回顧高解析匯出",
                "專屬 Pro 徽章框");
    }
}
