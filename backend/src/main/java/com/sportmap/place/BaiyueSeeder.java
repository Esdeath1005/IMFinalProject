package com.sportmap.place;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * 百岳資料表是空的時候，從 resources/data/baiyue.tsv 讀入 100 座百岳。
 * 檔案格式：# 開頭是說明，其他每行用 Tab 分隔：編號、山名、高度、行政區、國家公園、群組。
 *
 * Loads the 100 peaks from resources/data/baiyue.tsv when the table is empty.
 * Lines starting with # are comments; other lines are tab-separated: rank, name, height, counties, park, group.
 */
@Component
@Order(1)
public class BaiyueSeeder implements CommandLineRunner {

    static final String FILE = "data/baiyue.tsv";

    private final BaiyuePeakRepository repository;

    public BaiyueSeeder(BaiyuePeakRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(String... args) throws IOException {
        if (repository.count() > 0) {
            return;
        }
        repository.saveAll(read());
    }

    static List<BaiyuePeak> read() throws IOException {
        List<BaiyuePeak> peaks = new ArrayList<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                new ClassPathResource(FILE).getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                String[] c = line.split("\t", -1);
                peaks.add(new BaiyuePeak(Integer.parseInt(c[0]), c[1], Integer.parseInt(c[2]), c[3], c[4], c[5]));
            }
        }
        return peaks;
    }
}
