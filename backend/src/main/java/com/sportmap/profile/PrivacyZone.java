package com.sportmap.profile;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/**
 * 隱私區域（像 Strava）：圓心＋半徑內的打卡位置，別人看不到精確位置。對應資料表 privacy_zones。
 * Privacy zone, like Strava's: check-ins inside the circle don't show their exact location to others.
 */
@Entity
@Table(name = "privacy_zones", indexes = @Index(name = "idx_privacy_zones_user", columnList = "userId"))
public class PrivacyZone {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    // 名稱，例如「家」「公司」/ Label such as Home or Work
    @Column(nullable = false, length = 20)
    private String label;

    @Column(nullable = false)
    private double latitude;

    @Column(nullable = false)
    private double longitude;

    // 半徑（公尺，200～1600）/ Radius in meters (200–1600)
    @Column(nullable = false)
    private int radiusM;

    @Column(nullable = false)
    private Instant createdAt;

    protected PrivacyZone() {
    }

    public PrivacyZone(Long userId, String label, double latitude, double longitude, int radiusM) {
        this.userId = userId;
        this.label = label;
        this.latitude = latitude;
        this.longitude = longitude;
        this.radiusM = radiusM;
        this.createdAt = Instant.now();
    }

    /** 某點是否在區域內（大圓距離）/ Whether a point lies inside (great-circle distance) */
    public boolean contains(double lat, double lng) {
        return distanceMeters(latitude, longitude, lat, lng) <= radiusM;
    }

    static double distanceMeters(double lat1, double lng1, double lat2, double lng2) {
        double r = 6_371_000;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * r * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getLabel() {
        return label;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public int getRadiusM() {
        return radiusM;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
