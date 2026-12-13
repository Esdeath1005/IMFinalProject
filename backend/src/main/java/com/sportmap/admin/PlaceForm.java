package com.sportmap.admin;

import java.util.LinkedHashMap;
import java.util.Map;

import com.sportmap.place.Place;
import com.sportmap.place.PlaceStatus;
import com.sportmap.place.SportType;

/**
 * 後台「新增／編輯地點」表單。欄位都用字串接，填錯時可以原樣顯示回去並標出錯誤。
 * The admin add/edit place form. Every field is a string so wrong input can be shown again with its error.
 */
public class PlaceForm {

    // 台灣本島的經緯度範圍，超出就畫不到手繪地圖上 / Main-island bounds; pins outside cannot be drawn on the map
    static final double MIN_LAT = 21.85, MAX_LAT = 25.35, MIN_LON = 119.9, MAX_LON = 122.05;

    private String name = "";
    private String county = "";
    private String township = "";
    private String sportType = "";
    private String latitude = "";
    private String longitude = "";
    private String elevationM = "";
    private String distanceKm = "";
    private String climbM = "";
    private String difficulty = "";
    private String status = PlaceStatus.LISTED.name();

    // 檢查後轉好的值 / Parsed values, filled by validate()
    private SportType parsedSport;
    private double parsedLat, parsedLon;
    private Integer parsedElevation, parsedClimb;
    private Double parsedDistance;
    private PlaceStatus parsedStatus;

    public PlaceForm() {
    }

    // 把現有地點填進表單 / Fill the form from an existing place
    static PlaceForm of(Place p) {
        PlaceForm f = new PlaceForm();
        f.name = p.getName();
        f.county = p.getCounty();
        f.township = text(p.getTownship());
        f.sportType = p.getSportType().name();
        f.latitude = String.valueOf(p.getLatitude());
        f.longitude = String.valueOf(p.getLongitude());
        f.elevationM = text(p.getElevationM());
        f.distanceKm = text(p.getDistanceKm());
        f.climbM = text(p.getClimbM());
        f.difficulty = text(p.getDifficulty());
        f.status = p.getStatus().name();
        return f;
    }

    /**
     * 檢查每個欄位，回傳「欄位 → 錯誤訊息」，沒有錯就是空的。
     * Validates every field; returns field → error message, empty when all is well.
     */
    Map<String, String> validate() {
        Map<String, String> errors = new LinkedHashMap<>();
        name = trim(name);
        county = trim(county);
        township = trim(township);
        difficulty = trim(difficulty);
        if (name.isEmpty()) errors.put("name", "請填地點名稱");
        else if (name.length() > 100) errors.put("name", "名稱最多 100 個字");
        if (county.isEmpty()) errors.put("county", "請選縣市");
        else if (county.length() > 20) errors.put("county", "縣市最多 20 個字");
        if (township.length() > 20) errors.put("township", "鄉鎮最多 20 個字");
        try {
            parsedSport = SportType.valueOf(trim(sportType));
        } catch (IllegalArgumentException e) {
            errors.put("sportType", "請選運動類型");
        }
        try {
            parsedStatus = PlaceStatus.valueOf(trim(status));
        } catch (IllegalArgumentException e) {
            errors.put("status", "請選狀態");
        }
        Double lat = number(latitude), lon = number(longitude);
        if (lat == null) errors.put("latitude", "請填緯度數字，例如 24.14");
        else if (lat < MIN_LAT || lat > MAX_LAT) errors.put("latitude", "緯度要在台灣本島範圍 " + MIN_LAT + "～" + MAX_LAT);
        else parsedLat = lat;
        if (lon == null) errors.put("longitude", "請填經度數字，例如 121.27");
        else if (lon < MIN_LON || lon > MAX_LON) errors.put("longitude", "經度要在台灣本島範圍 " + MIN_LON + "～" + MAX_LON);
        else parsedLon = lon;
        parsedElevation = optionalInt("elevationM", elevationM, 0, 3952, errors, "海拔要是 0～3952 的整數（公尺）");
        parsedClimb = optionalInt("climbM", climbM, 0, 5000, errors, "爬升要是 0～5000 的整數（公尺）");
        Double d = trim(distanceKm).isEmpty() ? null : number(distanceKm);
        if (!trim(distanceKm).isEmpty() && (d == null || d <= 0 || d > 500)) {
            errors.put("distanceKm", "距離要是大於 0、最多 500 的數字（公里）");
        } else {
            parsedDistance = d;
        }
        if (!difficulty.isEmpty() && !AdminLabels.DIFFICULTIES.contains(difficulty)) {
            errors.put("difficulty", "難度只能是入門、中級或進階");
        }
        return errors;
    }

    // 把表單內容寫進地點（先呼叫 validate）/ Copy the form into a place (call validate first)
    void applyTo(Place p) {
        p.update(name, county, blankToNull(township), parsedSport, parsedLat, parsedLon, parsedElevation,
                parsedDistance, parsedClimb, blankToNull(difficulty));
        p.setStatus(parsedStatus);
    }

    Place newPlace() {
        Place p = new Place(name, county, parsedSport, parsedLat, parsedLon);
        applyTo(p);
        return p;
    }

    private static Integer optionalInt(String field, String value, int min, int max, Map<String, String> errors,
                                       String message) {
        String v = trim(value);
        if (v.isEmpty()) return null;
        try {
            int n = Integer.parseInt(v);
            if (n >= min && n <= max) return n;
        } catch (NumberFormatException ignored) {
            // 下面一起回報 / Reported below
        }
        errors.put(field, message);
        return null;
    }

    private static Double number(String value) {
        try {
            double d = Double.parseDouble(trim(value));
            return Double.isFinite(d) ? d : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String trim(String s) { return s == null ? "" : s.trim(); }
    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
    private static String text(Object o) { return o == null ? "" : o.toString(); }

    // Spring 綁定表單用的 getter／setter / Getters and setters for Spring form binding
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCounty() { return county; }
    public void setCounty(String county) { this.county = county; }
    public String getTownship() { return township; }
    public void setTownship(String township) { this.township = township; }
    public String getSportType() { return sportType; }
    public void setSportType(String sportType) { this.sportType = sportType; }
    public String getLatitude() { return latitude; }
    public void setLatitude(String latitude) { this.latitude = latitude; }
    public String getLongitude() { return longitude; }
    public void setLongitude(String longitude) { this.longitude = longitude; }
    public String getElevationM() { return elevationM; }
    public void setElevationM(String elevationM) { this.elevationM = elevationM; }
    public String getDistanceKm() { return distanceKm; }
    public void setDistanceKm(String distanceKm) { this.distanceKm = distanceKm; }
    public String getClimbM() { return climbM; }
    public void setClimbM(String climbM) { this.climbM = climbM; }
    public String getDifficulty() { return difficulty; }
    public void setDifficulty(String difficulty) { this.difficulty = difficulty; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
