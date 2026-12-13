package com.sportmap.trip.weather;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;

/**
 * 天氣 API（工作包 I，功能 #23）。
 * Weather API (work package I, feature #23).
 *
 * GET /api/weather?placeId=1                  這個地點接下來 24 小時 / the next 24 hours at this place
 * GET /api/weather?placeId=1&date=2026-12-19  這個地點某一天 / one day at this place
 */
@RestController
public class WeatherController {

    private final WeatherService weather;
    private final PlaceRepository places;

    public WeatherController(WeatherService weather, PlaceRepository places) {
        this.weather = weather;
        this.places = places;
    }

    @GetMapping("/api/weather")
    public WeatherForecast forecast(@RequestParam Long placeId,
                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Place place = places.findById(placeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到這個地點 / Place not found"));
        return weather.forecast(place, date, LocalDateTime.now());
    }
}
