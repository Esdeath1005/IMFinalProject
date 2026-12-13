package com.sportmap.checkin;

/**
 * 防作弊檢查沒通過，這次打卡不存檔。App 會把 reason 顯示給使用者。
 * An anti-cheat check failed and the check-in is not saved. The app shows the reason to the user.
 */
public class CheckInRejectedException extends RuntimeException {

    // 與地點的距離（公尺），沒有算距離時是 null / Distance to the place in meters, null if not computed
    private final Integer distanceM;

    public CheckInRejectedException(String reason, Integer distanceM) {
        super(reason);
        this.distanceM = distanceM;
    }

    public Integer getDistanceM() {
        return distanceM;
    }
}
