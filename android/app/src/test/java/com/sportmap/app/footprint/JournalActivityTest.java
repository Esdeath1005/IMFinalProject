package com.sportmap.app.footprint;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import com.google.android.material.chip.ChipGroup;
import com.sportmap.app.FakeCall;
import com.sportmap.app.R;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Response;

/**
 * 日誌畫面測試：後端用假的，不用開模擬器。
 * Journal screen tests with a fake backend; no emulator needed.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class JournalActivityTest {

    private final JournalApi real = JournalActivity.api;
    private JournalActivity activity;
    private JournalApi.Content saved;
    private Response<JournalApi.Journal> saveResponse;   // null = 連不到後端 / unreachable

    @After
    public void tearDown() {
        JournalActivity.api = real;
    }

    @Test
    public void emptyJournalShowsCheckInInfoAndHidesDemoParts() {
        open(Response.success(journal(null, null, null)));
        assertEquals("2024/07/12 週五 · 南投縣 · 登山", text(R.id.text_meta));
        assertEquals("合歡山主峰（還沒有標題）", text(R.id.text_title));
        assertTrue(text(R.id.text_note).startsWith("還沒有寫心得"));
        assertEquals(0, ((ViewGroup) activity.findViewById(R.id.group_view_tags)).getChildCount());
        assertEquals(View.GONE, activity.findViewById(R.id.card_track).getVisibility());
        assertEquals(View.GONE, activity.findViewById(R.id.row_photos_top).getVisibility());
        List<String> record = texts(activity.findViewById(R.id.list_record));
        assertTrue(record.contains("補登"));
        assertTrue(record.contains("2024/07/12"));
        assertFalse(record.contains("雪季限定徽章（史詩）"));
    }

    @Test
    public void writeAndSaveJournal() {
        open(Response.success(journal(null, null, null)));
        activity.findViewById(R.id.btn_edit).performClick();
        ((TextView) activity.findViewById(R.id.edit_title)).setText("  補登老照片  ");
        ((TextView) activity.findViewById(R.id.edit_note)).setText("那天下雨");
        tagGroup(0).getChildAt(2).performClick();   // 天氣：雨 / weather: rain
        saveResponse = Response.success(journal("補登老照片", "那天下雨", "雨"));
        activity.findViewById(R.id.btn_edit).performClick();   // 儲存 / save
        assertEquals("補登老照片", saved.title);
        assertEquals("那天下雨", saved.note);
        assertEquals("雨", saved.weather);
        assertNull(saved.mood);
        assertEquals(View.VISIBLE, activity.findViewById(R.id.group_view).getVisibility());
        assertEquals("補登老照片", text(R.id.text_title));
        assertTrue(texts(activity.findViewById(R.id.group_view_tags)).contains("天氣 雨"));
    }

    @Test
    public void tappingChosenTagClearsIt() {
        open(Response.success(journal("標題", null, "晴")));
        activity.findViewById(R.id.btn_edit).performClick();
        tagGroup(0).getChildAt(0).performClick();   // 再按一次「晴」/ tap "sunny" again
        saveResponse = Response.success(journal("標題", null, null));
        activity.findViewById(R.id.btn_edit).performClick();
        assertNull(saved.weather);
        assertEquals("標題", saved.title);
    }

    @Test
    public void failedSaveKeepsWhatWasTyped() {
        open(Response.success(journal(null, null, null)));
        activity.findViewById(R.id.btn_edit).performClick();
        ((TextView) activity.findViewById(R.id.edit_note)).setText("很長的心得");
        saveResponse = null;
        activity.findViewById(R.id.btn_edit).performClick();
        assertEquals(View.VISIBLE, activity.findViewById(R.id.group_edit).getVisibility());
        assertEquals("很長的心得", text(R.id.edit_note));
        assertEquals("儲存", text(R.id.btn_edit));
        assertTrue(activity.findViewById(R.id.btn_edit).isEnabled());

        saveResponse = Response.error(400, ResponseBody.create(MediaType.get("application/json"), "{}"));
        activity.findViewById(R.id.btn_edit).performClick();
        assertEquals(View.VISIBLE, activity.findViewById(R.id.group_edit).getVisibility());
    }

    @Test
    public void failedLoadDisablesEditing() {
        open(null);
        assertEquals("讀不到這篇日誌", text(R.id.text_title));
        assertFalse(activity.findViewById(R.id.btn_edit).isEnabled());
    }

    // ===== 小工具 / Helpers =====

    private void open(Response<JournalApi.Journal> loadResponse) {
        JournalActivity.api = new JournalApi() {
            @Override
            public Call<Journal> get(long checkInId) {
                assertEquals(5, checkInId);
                return FakeCall.of(loadResponse);
            }

            @Override
            public Call<Journal> save(long checkInId, Content content) {
                saved = content;
                return FakeCall.of(saveResponse);
            }
        };
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), JournalActivity.class)
                .putExtra(JournalActivity.EXTRA_PLACE, "合歡山主峰")
                .putExtra(JournalActivity.EXTRA_CHECKIN_ID, 5L);
        activity = Robolectric.buildActivity(JournalActivity.class, intent).setup().get();
    }

    private static JournalApi.Journal journal(String title, String note, String weather) {
        JournalApi.Journal j = new JournalApi.Journal();
        j.checkInId = 5;
        j.placeName = "合歡山主峰";
        j.county = "南投縣";
        j.sportType = "HIKE";
        j.method = "MANUAL";
        j.verified = false;
        j.checkedInAt = "2024-07-12T12:00:00";
        j.title = title;
        j.note = note;
        j.weather = weather;
        return j;
    }

    // 編輯模式的第 n 組標籤（0 天氣、1 心情、2 難度）/ The n-th tag group in edit mode
    private ChipGroup tagGroup(int n) {
        ViewGroup pickers = activity.findViewById(R.id.group_tag_pickers);
        int seen = 0;
        for (int i = 0; i < pickers.getChildCount(); i++) {
            if (pickers.getChildAt(i) instanceof ChipGroup && seen++ == n) {
                return (ChipGroup) pickers.getChildAt(i);
            }
        }
        throw new AssertionError("no tag group " + n);
    }

    private String text(int id) {
        return ((TextView) activity.findViewById(id)).getText().toString();
    }

    private static List<String> texts(View view) {
        List<String> out = new ArrayList<>();
        if (view instanceof TextView) {
            out.add(((TextView) view).getText().toString());
        } else if (view instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                out.addAll(texts(((ViewGroup) view).getChildAt(i)));
            }
        }
        return out;
    }
}
