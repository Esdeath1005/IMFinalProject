package com.sportmap.gamification;

/**
 * 徽章稀有度（功能 #16），由低到高。稀有以上只算「已驗證」的打卡：補登不會拿到稀有徽章（打卡畫面也這樣寫）。
 * Badge rarity (feature #16), lowest first. Rare and above only count verified check-ins:
 * backfilled (補登) check-ins never earn a rare badge, as the check-in screen says.
 */
public enum Rarity {
    COMMON("普通"),
    RARE("稀有"),
    EPIC("史詩"),
    LEGENDARY("傳說");

    private final String label;

    Rarity(String label) {
        this.label = label;
    }

    /** App 顯示的中文 / Chinese label shown in the app */
    public String label() {
        return label;
    }

    /** 是否只算已驗證的打卡 / Whether only verified check-ins count */
    public boolean verifiedOnly() {
        return this != COMMON;
    }
}
