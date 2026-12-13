package com.sportmap.place;

/**
 * 一個縣市與它的地點數，GET /api/places/counties 回傳的每一筆。
 * One county and its number of places; one item of GET /api/places/counties.
 */
public record CountyCount(String county, long placeCount) {
}
