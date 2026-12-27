package com.sportmap.admin;

/**
 * 可疑打卡的規則。第 3 份的 CheckInService 已經擋掉超過門檻的打卡，這裡標的是「過了門檻、但接近邊緣」的打卡，
 * 交給管理員人工判斷。
 *
 * Rules for flagging check-ins. Share 3's CheckInService already refuses check-ins past its limits; these flag the
 * ones that passed but sit close to the edge, so an admin can judge them.
 */
public enum SuspicionRule {
    // GPS 精準度差（門檻 100 m，超過 50 m 就標）/ Poor GPS accuracy (limit 100 m, flagged above 50 m)
    LOW_ACCURACY("定位精準度低"),
    // 離地點太遠（門檻 200 m，超過 150 m 就標）/ Far from the place (limit 200 m, flagged above 150 m)
    FAR_FROM_PLACE("距離接近門檻"),
    // 和上一次打卡比，移動太快（門檻 300 km/h，超過 120 km/h 就標）/ Moved too fast since the last check-in
    TOO_FAST("移動速度異常"),
    // 照片拍攝時間比上傳早 3 天以上 / Photo taken 3 or more days before it was uploaded
    OLD_PHOTO("照片時間太早"),
    // 同一天已驗證打卡 5 次以上 / Five or more verified check-ins on one day
    MANY_IN_DAY("一天打卡太多");

    private final String label;

    SuspicionRule(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
