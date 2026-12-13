package com.sportmap.app.profile;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.sportmap.app.R;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SegmentGroup;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.profile.ProfileModels.Preferences;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 設定 → 偏好設定（工作包 B）：語言、距離單位、時區、深色模式、預設地圖樣式、預設圖層。每次修改立刻存檔。
 * 註：目前 App 只有淺色配色，深色模式的選擇會存起來，等組長補深色配色後生效；英文介面同理。
 *
 * Settings → preferences (work package B): language, distance unit, time zone, theme, default map style and layers.
 * Note: the app only has light colors for now; the theme (and English) choice is saved and takes effect once the
 * team lead adds dark colors and translations.
 */
public class PreferencesActivity extends SimplePageActivity {

    private static final String[] LANGS = {"zh-TW", "en"};
    private static final String[] UNITS = {"KM", "MI"};
    private static final String[] THEMES = {"SYSTEM", "LIGHT", "DARK"};
    private static final String[] MAP_STYLES = {"STANDARD", "TERRAIN", "MINIMAL"};
    private static final String[][] LAYERS = {{"PLACES", "地點"}, {"CHECKINS", "我的打卡"}, {"FRIENDS", "好友足跡"},
            {"EVENTS", "賽事"}, {"HEATMAP", "熱門程度"}};
    private static final String[][] ZONES = {{"Asia/Taipei", "台北（UTC+8）"}, {"Asia/Tokyo", "東京（UTC+9）"},
            {"Asia/Hong_Kong", "香港（UTC+8）"}, {"America/Los_Angeles", "洛杉磯"}, {"Europe/London", "倫敦"}};

    private final ProfileApi api = ApiClient.create(ProfileApi.class);

    private SegmentGroup language;
    private SegmentGroup unit;
    private SegmentGroup theme;
    private SegmentGroup mapStyle;
    private TextView zoneValue;
    private ChipGroup layers;
    private boolean filling = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageTitle("偏好設定");
        filling = true;

        LinearLayout general = Rows.card(this);
        language = Pages.segmentRow(general, "語言", "英文介面翻譯完成後生效", new String[]{"繁體中文", "English"}, 0,
                i -> save("language", LANGS[i]));
        unit = Pages.segmentRow(general, "距離單位", "統計、行程、排行榜的距離", new String[]{"公里", "英里"}, 0,
                i -> save("distanceUnit", UNITS[i]));
        zoneValue = Pages.navRow(general, 0, "時區", "台北（UTC+8）", v -> pickZone());
        content.addView(general);

        LinearLayout look = Rows.card(this);
        theme = Pages.segmentRow(look, "深色模式", "跟隨手機、淺色、深色", new String[]{"跟隨系統", "淺色", "深色"}, 0, i -> save("theme", THEMES[i]));
        content.addView(look);
        content.addView(Pages.note(this, "目前 App 只有淺色配色，深色選擇會先存起來，組長補上深色配色後就會套用。"));

        addSection(content, "地圖");
        LinearLayout map = Rows.card(this);
        mapStyle = Pages.segmentRow(map, "預設地圖樣式", null, new String[]{"標準", "地形", "簡潔"}, 0,
                i -> save("mapStyle", MAP_STYLES[i]));
        content.addView(map);
        content.addView(text("預設顯示的圖層", 13, false, R.color.text_secondary), matchWrap(14));
        layers = new ChipGroup(this);
        layers.setId(R.id.chips_layers);
        layers.setChipSpacingHorizontal(Ui.dp(this, 6));
        for (String[] l : LAYERS) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, layers, false);
            chip.setText(l[1]);
            chip.setChecked(l[0].equals("PLACES") || l[0].equals("CHECKINS"));
            chip.setOnCheckedChangeListener((b, c) -> saveLayers());
            layers.addView(chip);
        }
        content.addView(layers, matchWrap(6));

        filling = false;
        if (Session.isSignedIn()) {
            Api.call(api.preferences(), this, this::fill, Api.toast(this));
        }
    }

    private void fill(Preferences p) {
        filling = true;
        language.select(Math.max(0, index(LANGS, p.language)));
        unit.select(Math.max(0, index(UNITS, p.distanceUnit)));
        theme.select(Math.max(0, index(THEMES, p.theme)));
        mapStyle.select(Math.max(0, index(MAP_STYLES, p.mapStyle)));
        zoneValue.setText(zoneLabel(p.timeZone));
        for (int i = 0; i < LAYERS.length; i++) {
            ((Chip) layers.getChildAt(i)).setChecked(p.defaultLayers != null && p.defaultLayers.contains(LAYERS[i][0]));
        }
        filling = false;
    }

    private void pickZone() {
        String[] labels = new String[ZONES.length];
        for (int i = 0; i < ZONES.length; i++) {
            labels[i] = ZONES[i][1];
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("時區")
                .setItems(labels, (d, which) -> {
                    zoneValue.setText(labels[which]);
                    save("timeZone", ZONES[which][0]);
                })
                .show();
    }

    private static String zoneLabel(String id) {
        for (String[] z : ZONES) {
            if (z[0].equals(id)) {
                return z[1];
            }
        }
        return id;
    }

    private void saveLayers() {
        List<String> chosen = new ArrayList<>();
        for (int i = 0; i < LAYERS.length; i++) {
            if (((Chip) layers.getChildAt(i)).isChecked()) {
                chosen.add(LAYERS[i][0]);
            }
        }
        save("defaultLayers", chosen);
    }

    private void save(String field, Object value) {
        if (filling) {
            return;
        }
        if (!Pages.requireSignIn(this)) {
            return;
        }
        Map<String, Object> changes = new HashMap<>();
        changes.put(field, value);
        Api.call(api.updatePreferences(changes), this, p -> Pages.saved(this), e -> {
            Api.toast(this).run(e);
            Api.call(api.preferences(), this, this::fill, x -> { });
        });
    }

    private static int index(String[] values, String value) {
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(value)) {
                return i;
            }
        }
        return -1;
    }
}
