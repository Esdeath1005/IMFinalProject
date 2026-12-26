package com.sportmap.place;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * 登山路線上的一個點：離登山口幾公里、海拔幾公尺。給規劃行程的爬升剖面圖用。
 * One point on a hiking route: km from the trailhead and its elevation. Used by the trip planner's elevation profile.
 * 對應資料表 place_profiles / Maps to the place_profiles table.
 */
@Entity
@Table(name = "place_profiles", uniqueConstraints = @UniqueConstraint(columnNames = {"place_id", "seq"}))
public class ProfilePoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 哪個地點（places.id）/ Which place (places.id)
    @Column(nullable = false)
    private Long placeId;

    // 從登山口算起第幾個點，0 開始 / Order from the trailhead, starting at 0
    @Column(nullable = false)
    private int seq;

    // 離登山口的里程（公里）/ Km from the trailhead
    @Column(nullable = false)
    private double distanceKm;

    // 海拔（公尺）/ Elevation in meters
    @Column(nullable = false)
    private int elevationM;

    // 路標名稱，例如「排雲山莊」，沒有是 null / Waypoint name, null if none
    @Column(length = 40)
    private String waypoint;

    // 資料出處，一定要有 / Where the number comes from; required
    @Column(nullable = false, length = 200)
    private String source;

    // JPA 需要無參數建構子 / JPA requires a no-arg constructor
    protected ProfilePoint() {
    }

    public ProfilePoint(Long placeId, int seq, double distanceKm, int elevationM, String waypoint, String source) {
        this.placeId = placeId;
        this.seq = seq;
        this.distanceKm = distanceKm;
        this.elevationM = elevationM;
        this.waypoint = waypoint;
        this.source = source;
    }

    public Long getPlaceId() { return placeId; }
    public int getSeq() { return seq; }
    public double getDistanceKm() { return distanceKm; }
    public int getElevationM() { return elevationM; }
    public String getWaypoint() { return waypoint; }
    public String getSource() { return source; }

    /** 內容一樣嗎（不比 id）/ Same content, ignoring the id */
    boolean sameAs(ProfilePoint other) {
        return seq == other.seq && Double.compare(distanceKm, other.distanceKm) == 0 && elevationM == other.elevationM
                && java.util.Objects.equals(waypoint, other.waypoint) && source.equals(other.source);
    }
}
