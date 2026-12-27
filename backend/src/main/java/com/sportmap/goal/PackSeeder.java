package com.sportmap.goal;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;

/**
 * 後端啟動時匯入主題包檔案。只有檔案的 version 比資料庫新才會更新，所以管理員在後台改過的目標不會被蓋掉。
 * 排在 PlaceSeeder（@Order(1)）之後，因為要檢查地點名稱。
 *
 * Imports the pack files on start. A pack is updated only when its file has a newer version than the database,
 * so goals changed in the back office survive restarts. Runs after PlaceSeeder (@Order(1)) to check place names.
 */
@Component
@Order(2)
public class PackSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(PackSeeder.class);
    private static final ZoneId TAIPEI = ZoneId.of("Asia/Taipei");

    private final ThemePackRepository packs;
    private final PlaceRepository places;

    public PackSeeder(ThemePackRepository packs, PlaceRepository places) {
        this.packs = packs;
        this.places = places;
    }

    @Override
    @Transactional
    public void run(String... args) {
        importPacks(PackFiles.load());
    }

    void importPacks(List<PackFile> files) {
        Set<String> placeNames = places.findAll().stream().map(Place::getName).collect(Collectors.toSet());
        for (PackFile file : files) {
            List<String> unknown = PackFiles.unknownPlaces(file, placeNames);
            if (!unknown.isEmpty()) {
                log.error("跳過主題包 {}，沒有這些地點 / Skipped pack, unknown places: {}", file.code(), unknown);
                continue;
            }
            ThemePack pack = packs.findByCode(file.code()).orElseGet(() -> new ThemePack(file.code()));
            if (file.version() > pack.getFileVersion()) {
                pack.apply(file, LocalDateTime.now(TAIPEI));
                packs.save(pack);
                log.info("已匯入主題包 / Imported pack {} v{}", file.code(), file.version());
            }
        }
    }
}
