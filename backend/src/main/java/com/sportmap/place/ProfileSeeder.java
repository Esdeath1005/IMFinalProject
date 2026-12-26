package com.sportmap.place;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
 * replaced as a whole, and a route removed from the file is removed from the database. Matches places by name, so it
 * runs after PlaceSeeder (order 1).
 *
 * 這個檔案會用手改，所以寫錯一行只會跳過那條路線並印出警告，不會讓整個後端開不起來。
 * The file is edited by hand, so a bad line only skips its route with a warning; it never stops the backend.
 */
@Component
@Order(2)
public class ProfileSeeder implements CommandLineRunner {

    static final String FILE = "data/elevation-profiles.tsv";
    private static final Logger log = LoggerFactory.getLogger(ProfileSeeder.class);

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
        List<String> problems = new ArrayList<>();
        load(read(problems));
        problems.forEach(log::warn);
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

    /** 讀資料檔；看不懂的行寫進 problems / Reads the data file; lines it cannot read are described in problems */
    static Map<String, List<Line>> read(List<String> problems) throws IOException {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                new ClassPathResource(FILE).getInputStream(), StandardCharsets.UTF_8))) {
            return parse(in.lines().toList(), problems);
        }
    }

    // 地點名稱 → 由登山口到山頂的點。有一行看不懂就整條路線不用，少一個點的剖面圖會誤導人
    // Place name → points from trailhead to summit. A bad line drops its whole route: a profile missing a point misleads
    static Map<String, List<Line>> parse(List<String> lines, List<String> problems) {
        Map<String, List<Line>> routes = new LinkedHashMap<>();
        List<String> bad = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (i == 0 && line.startsWith("\uFEFF")) {
                line = line.substring(1);   // 記事本存檔可能在最前面加 BOM / Notepad may add a BOM at the start
            }
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            Line point = parseLine(line);
            if (point == null) {
                bad.add(line);
                problems.add(FILE + " 第 " + (i + 1) + " 行看不懂，這條路線先不用（欄位要用 Tab 分隔：地點、里程、海拔、路標、出處）"
                        + " / line " + (i + 1) + " is not readable, its route is skipped");
            } else {
                routes.computeIfAbsent(line.substring(0, line.indexOf('\t')).trim(), k -> new ArrayList<>()).add(point);
            }
        }
        routes.keySet().removeIf(name -> bad.stream().anyMatch(b -> b.trim().startsWith(name)));
        return routes;
    }

    // 一行的內容，格式不對回 null；長度上限和 ProfilePoint 的欄位一樣 / One line, or null if malformed; lengths match ProfilePoint's columns
    private static Line parseLine(String line) {
        String[] c = line.split("\t", -1);
        if (c.length < 5 || c[0].isBlank() || c[3].length() > 40 || c[4].isBlank() || c[4].length() > 200) {
            return null;
        }
        try {
            return new Line(Double.parseDouble(c[1].trim()), Integer.parseInt(c[2].trim()), c[3].isBlank() ? null : c[3].trim(), c[4].trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
