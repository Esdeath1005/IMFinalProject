package com.sportmap.place;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 地點（地圖上的一個 pin）/ A place, shown as one pin on the map.
 * 對應資料表 places / Maps to the places table.
 */
@Entity
@Table(name = "places")
public class Place {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 地點名稱，例如「合歡山主峰」/ Place name
    @Column(nullable = false, length = 100)
    private String name;

    // 縣市，例如「南投縣」/ County or city
    @Column(nullable = false, length = 20)
    private String county;

    // 運動類型 / Sport type
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private SportType sportType;

    // 緯度、經度（WGS84）/ Latitude and longitude (WGS84)
    @Column(nullable = false)
    private double latitude;

    @Column(nullable = false)
    private double longitude;

    // 鄉鎮市區，例如「仁愛鄉」/ Township or district
    @Column(length = 20)
    private String township;

    // 海拔（公尺），只有登山有，其他是 null / Elevation in meters; hiking only, otherwise null
    private Integer elevationM;

    // 路線長度（公里）：登山是登山口到山頂的單程，其他運動是整條路線；沒有固定路線的是 null
    // Route length in km: one way from trailhead to summit for hiking, the whole course for other sports; null if none
    private Double distanceKm;

    // 累積爬升（公尺），只填有把握的登山路線，其他是 null / Total climb in meters; only for hikes we are sure about
    private Integer climbM;

    // 百岳編號（baiyue_peaks.rank），不是百岳就是 null / 100-peaks rank, or null if not one of them
    private Integer baiyueRank;

    // 難度：入門、中級、進階 / Difficulty: 入門 (easy), 中級 (medium), 進階 (hard)
    @Column(length = 10)
    private String difficulty;

    // 上架狀態，null 當成上架中（加這個欄位以前的舊資料）/ Listing status; null means listed (rows from before this column)
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private PlaceStatus status = PlaceStatus.LISTED;

    // 資料來源，null 當成官方資料 / Data source; null means official
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private PlaceSource source = PlaceSource.OFFICIAL;

    // JPA 需要無參數建構子 / JPA requires a no-arg constructor
    protected Place() {
    }

    public Place(String name, String county, SportType sportType, double latitude, double longitude) {
        this.name = name;
        this.county = county;
        this.sportType = sportType;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getCounty() { return county; }
    public SportType getSportType() { return sportType; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public String getTownship() { return township; }
    public Integer getElevationM() { return elevationM; }
    public Double getDistanceKm() { return distanceKm; }
    public String getDifficulty() { return difficulty; }
    public Integer getClimbM() { return climbM; }
    public Integer getBaiyueRank() { return baiyueRank; }
    public PlaceStatus getStatus() { return status == null ? PlaceStatus.LISTED : status; }
    public PlaceSource getSource() { return source == null ? PlaceSource.OFFICIAL : source; }

    public void setStatus(PlaceStatus status) { this.status = status; }
    public void setSource(PlaceSource source) { this.source = source; }

    /**
     * 管理後台編輯地點：整筆覆蓋（空白欄位就存 null）。百岳編號不在這裡改。
     * Admin edit: replaces every editable field (blank becomes null). The 100-peaks rank is not edited here.
     */
    public void update(String name, String county, String township, SportType sportType, double latitude,
                       double longitude, Integer elevationM, Double distanceKm, Integer climbM, String difficulty) {
        this.name = name;
        this.county = county;
        this.township = township;
        this.sportType = sportType;
        this.latitude = latitude;
        this.longitude = longitude;
        this.elevationM = elevationM;
        this.distanceKm = distanceKm;
        this.climbM = climbM;
        this.difficulty = difficulty;
    }

    /**
     * 補上還是空的詳細資料，已經有值的欄位不動（管理員改過的資料不會被蓋掉）。回傳是否有改到。
     * Fill in detail fields that are still empty; fields that already have a value stay as they are
     * (so admin edits are not overwritten). Returns whether anything changed.
     */
    public boolean fillMissing(String township, Integer elevationM, Double distanceKm, Integer climbM, String difficulty,
                               Integer baiyueRank) {
        boolean changed = false;
        if (this.baiyueRank == null && baiyueRank != null) { this.baiyueRank = baiyueRank; changed = true; }
        if (this.township == null && township != null) { this.township = township; changed = true; }
        if (this.elevationM == null && elevationM != null) { this.elevationM = elevationM; changed = true; }
        if (this.distanceKm == null && distanceKm != null) { this.distanceKm = distanceKm; changed = true; }
        if (this.climbM == null && climbM != null) { this.climbM = climbM; changed = true; }
        if (this.difficulty == null && difficulty != null) { this.difficulty = difficulty; changed = true; }
        return changed;
    }
}
