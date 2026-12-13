package com.sportmap.app.profile;

/**
 * 台灣 22 縣市，和後端 profile/TaiwanCounties 一致（用「台」不用「臺」）。編輯個人資料的「居住縣市」只能選這些。
 * Taiwan's 22 counties, identical to the backend's profile/TaiwanCounties (台, not 臺); the only choices for the
 * profile's county.
 */
final class TaiwanCounties {

    static final String[] ALL = {
            "基隆市", "台北市", "新北市", "桃園市", "新竹市", "新竹縣", "苗栗縣", "台中市", "彰化縣", "南投縣", "雲林縣",
            "嘉義市", "嘉義縣", "台南市", "高雄市", "屏東縣", "宜蘭縣", "花蓮縣", "台東縣", "澎湖縣", "金門縣", "連江縣"};

    private TaiwanCounties() {
    }
}
