package com.sportmap.app.trip;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;

/**
 * 登山路線的沿途海拔，對應後端 GET /api/places/{id}/elevation（不用登入）。
 * Elevations along a hiking route, from GET /api/places/{id}/elevation (no sign-in needed).
 */
public interface ElevationApi {

    @GET("api/places/{id}/elevation")
    Call<Route> route(@Path("id") long placeId);

    /** 欄位名稱必須和後端 ElevationView 一樣 / Field names must match the backend ElevationView */
    class Route {
        public long placeId;
        public String source;        // 資料出處，沒有沿途海拔是 null / Data source, null without points
        public List<Point> points;   // 登山口到山頂；沒有資料是空的 / Trailhead to summit; empty without data
    }

    /** 沿途的一個點 / One point on the route */
    class Point {
        public double km;
        public int elevationM;
        public String name;          // 路標，可能是 null / Waypoint name, may be null

        public Point() {
        }

        public Point(double km, int elevationM, String name) {
            this.km = km;
            this.elevationM = elevationM;
            this.name = name;
        }
    }
}
