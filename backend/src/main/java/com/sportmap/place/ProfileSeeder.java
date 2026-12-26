package com.sportmap.place;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 每次啟動把 resources/data/elevation-profiles.tsv 的沿途海拔放進 place_profiles。
 * 檔案內容改了就整條路線換新，檔案裡刪掉的路線也會從資料庫刪掉；用地點名稱比對，要在 PlaceSeeder（順序 1）之後執行。
 *
 * Loads resources/data/elevation-profiles.tsv into place_profiles on every start. A route whose lines changed is
 * replaced as a whole, and a route removed from the file is removed from the database. Matches places by name, so it runs after PlaceSeeder (order 1).
 */
@Component
@Order(2)
public class ProfileSeeder implements CommandLineRunner {

    static final String FILE = "data/elevation-profiles.tsv";

    /** 檔案的一行 / One line of the file */
    record Line(double km, int elevationM, String waypoint, String source) {
    }

    private final PlaceRepository places;
    private final ProfilePointRepository points;

    public ProfileSeeder(PlaceRepository places, ProfilePointRepository points) {
        this.places = places;
        this.points = points;
    }

    @Override
    @Transactional
    public void run(String... args) throws IOException {
        load(read());
    }

    /** 讓資料表和這些路線一致（測試也會用）/ Make the table match these routes (also used by tests) */
    @Transactional
    public void load(Map<String, List<Line>> routes) {
        for (Place place : places.findAll()) {
            List<Line> lines = routes.getOrDefault(place.getName(), List.of());
            List<ProfilePoint> wanted = new ArrayList<>();
            for (Line l : lines) {
                wanted.add(new ProfilePoint(place.getId(), wanted.size(), l.km(), l.elevationM(), l.waypoint(), l.source()));
            }
            List<ProfilePoint> current = points.findByPlaceIdOrderBySeq(place.getId());
            if (!same(current, wanted)) {
                points.deleteAllInBatch(current);   // 立刻刪除，才不會和新的一筆 seq 重複 / Delete at once so seq stays unique
                points.saveAll(wanted);
            }
        }
    }

    private static boolean same(List<ProfilePoint> a, List<ProfilePoint> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!a.get(i).sameAs(b.get(i))) {
                return false;
            }
        }
        return true;
    }

    // 地點名稱 → 由登山口到山頂的點 / Place name → points from trailhead to summit
    static Map<String, List<Line>> read() throws IOException {
        Map<String, List<Line>> routes = new LinkedHashMap<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                new ClassPathResource(FILE).getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                String[] c = line.split("\t", -1);
                routes.computeIfAbsent(c[0], k -> new ArrayList<>())
                        .add(new Line(Double.parseDouble(c[1]), Integer.parseInt(c[2]), c[3].isBlank() ? null : c[3], c[4]));
            }
        }
        return routes;
    }
}
