package com.sportmap.trip.weather;

import java.time.LocalDateTime;

/**
 * 某個時間的天氣：溫度（°C）、天氣現象（例如「晴」「多雲短暫雨」）、降雨機率（%，不知道是 null）、
 * 這段時間的最低溫（°C，結冰提醒用；逐時的鄉鎮預報就等於溫度）。
 * The weather at one time: temperature in °C, conditions (e.g. 晴 sunny), chance of rain in % (null if unknown),
 * and the period's minimum in °C for the ice warning (equal to the temperature for hourly township data).
 */
public record HourForecast(LocalDateTime time, Integer temperature, String weather, Integer rainChance,
                           Integer minTemperature) {
}
