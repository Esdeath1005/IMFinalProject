package com.sportmap.app.event;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.sportmap.app.R;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.ui.Sports;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.event.api.EventApi;
import com.sportmap.app.event.api.EventModels.BookmarkRequest;
import com.sportmap.app.event.api.EventModels.EventSummary;
import com.sportmap.app.social.api.ApiCalls;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Objects;

/**
 * 畫面 29 賽事日曆（工作包 J，功能 #24）：依月份與運動篩選、收藏，點了看賽事詳情。
 * 資料來自後端 GET /api/events?month=&sport=，收藏存在資料庫（PUT /api/events/{id}/bookmark）。
 * 賽事都是示範用的虛構活動；連不到後端時顯示同樣的示範資料。
 *
 * Screen 29: event calendar (work package J, feature #24): filter by month and sport, bookmark, open the detail.
 * Data comes from GET /api/events?month=&sport= and bookmarks are saved (PUT /api/events/{id}/bookmark).
 * All events are made up for the demo; the same demo data is shown when the backend is unreachable.
 */
public class EventsFragment extends Fragment {

    private static final int[] MONTHS = {12, 1, 2, 3};
    private static final String[] WEEKDAYS = {"週日", "週一", "週二", "週三", "週四", "週五", "週六"};

    private final EventApi api = ApiClient.create(EventApi.class);
    private final List<EventSummary> demo = EventDemo.events();

    private List<EventSummary> shown = new ArrayList<>();
    private boolean online = false;
    private int month = 1;
    private String sport = null;
    private LinearLayout cards;
    private TextView count;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_list, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        Context c = requireContext();
        LinearLayout list = view.findViewById(R.id.list);

        ChipGroup months = chipRow(list);
        months.setId(R.id.chips_month);
        for (int m : MONTHS) {
            addChip(months, m + " 月", m == month, null, () -> {
                month = m;
                refresh();
            });
        }
        ChipGroup sports = chipRow(list);
        addChip(sports, "全部", true, null, () -> {
            sport = null;
            refresh();
        });
        for (String s : Sports.ORDER) {
            addChip(sports, Sports.label(s), false, s, () -> {
                sport = s;
                refresh();
            });
        }
        count = new TextView(c);
        count.setTextSize(12);
        count.setTextColor(Ui.color(c, R.color.text_secondary));
        count.setPadding(0, Ui.dp(c, 8), 0, 0);
        list.addView(count);
        cards = new LinearLayout(c);
        cards.setId(R.id.list_events);
        cards.setOrientation(LinearLayout.VERTICAL);
        list.addView(cards);
        showDemo();
    }

    @Override
    public void onResume() {
        super.onResume();
        load();   // 從詳情頁回來時收藏狀態可能變了 / Bookmarks may have changed in the detail screen
    }

    // 換篩選：先顯示示範資料（離線）或保留畫面，再向後端拿 / On filter change: demo first offline, then load
    private void refresh() {
        if (!online) {
            showDemo();
        }
        load();
    }

    private void load() {
        int askedMonth = month;
        String askedSport = sport;
        ApiCalls.send(api.events(askedMonth, askedSport), requireContext(), this::isAdded, result -> {
            online = true;
            if (askedMonth == month && Objects.equals(askedSport, sport)) {
                shown = result;
                render();
            }
        }, () -> {
            online = false;
            ApiCalls.offline(requireContext());
        });
    }

    private void showDemo() {
        shown = new ArrayList<>();
        for (EventSummary e : demo) {
            int m = Integer.parseInt(e.date.split("-")[1]);
            if (m == month && (sport == null || sport.equals(e.sportType))) {
                shown.add(e);
            }
        }
        render();
    }

    private ChipGroup chipRow(LinearLayout list) {
        Context c = requireContext();
        HorizontalScrollView scroll = new HorizontalScrollView(c);
        scroll.setHorizontalScrollBarEnabled(false);
        ChipGroup group = new ChipGroup(c);
        group.setSingleSelection(true);
        group.setSelectionRequired(true);
        group.setSingleLine(true);
        group.setChipSpacingHorizontal(Ui.dp(c, 8));
        scroll.addView(group);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 4);
        list.addView(scroll, lp);
        return group;
    }

    private void addChip(ChipGroup group, String label, boolean checked, @Nullable String sportDot, Runnable onPick) {
        Chip chip = (Chip) LayoutInflater.from(requireContext()).inflate(R.layout.item_chip, group, false);
        chip.setText(label);
        chip.setChecked(checked);
        if (sportDot != null) {
            chip.setChipIconResource(R.drawable.bg_circle);
            chip.setChipIconTint(android.content.res.ColorStateList.valueOf(Ui.color(requireContext(), Sports.color(sportDot))));
            chip.setChipIconSize(Ui.dp(requireContext(), 8));
            chip.setChipIconVisible(true);
        }
        chip.setOnCheckedChangeListener((b, isChecked) -> {
            if (isChecked) {
                onPick.run();
            }
        });
        group.addView(chip);
    }

    private void render() {
        cards.removeAllViews();
        for (EventSummary e : shown) {
            cards.addView(card(e));
        }
        count.setText("共 " + shown.size() + " 場 · 示範用賽事，報名請以官方網站為準");
        if (shown.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText("這個月份沒有這類賽事");
            empty.setGravity(Gravity.CENTER);
            empty.setTextColor(Ui.color(requireContext(), R.color.text_secondary));
            empty.setPadding(0, Ui.dp(requireContext(), 24), 0, 0);
            cards.addView(empty);
        }
    }

    private View card(EventSummary e) {
        Context c = requireContext();
        String[] ymd = e.date.split("-");
        Calendar cal = Calendar.getInstance();
        cal.set(Integer.parseInt(ymd[0]), Integer.parseInt(ymd[1]) - 1, Integer.parseInt(ymd[2]));

        LinearLayout card = new LinearLayout(c);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        int p = Ui.dp(c, 12);
        card.setPadding(p, p, p, p);
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> startActivity(new Intent(c, EventDetailActivity.class)
                .putExtra(EventDetailActivity.EXTRA_ID, e.id)));

        // 日期方塊 / Date block
        LinearLayout date = new LinearLayout(c);
        date.setOrientation(LinearLayout.VERTICAL);
        date.setGravity(Gravity.CENTER_HORIZONTAL);
        date.setBackgroundResource(R.drawable.bg_box);
        date.setPadding(0, Ui.dp(c, 6), 0, Ui.dp(c, 6));
        date.addView(centered(Integer.parseInt(ymd[1]) + " 月", 11, false, R.color.text_secondary));
        date.addView(centered(String.valueOf(Integer.parseInt(ymd[2])), 22, true, R.color.text_primary));
        date.addView(centered(WEEKDAYS[cal.get(Calendar.DAY_OF_WEEK) - 1], 11, false, R.color.text_secondary));
        card.addView(date, new LinearLayout.LayoutParams(Ui.dp(c, 52), ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 8), 0);
        LinearLayout meta = new LinearLayout(c);
        meta.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(c);
        dot.setBackgroundResource(R.drawable.bg_circle);
        Ui.tintBackground(dot, Sports.color(e.sportType));
        meta.addView(dot, new LinearLayout.LayoutParams(Ui.dp(c, 8), Ui.dp(c, 8)));
        TextView m = centered(Sports.label(e.sportType) + " · " + e.county, 12, false, R.color.text_secondary);
        m.setPadding(Ui.dp(c, 6), 0, 0, 0);
        meta.addView(m);
        texts.addView(meta);
        TextView name = centered(e.name, 16, true, R.color.text_primary);
        name.setGravity(Gravity.START);
        name.setPadding(0, Ui.dp(c, 3), 0, 0);
        texts.addView(name);
        TextView reg = centered(e.registration, 12, false, e.registrationOpen ? R.color.status_verified_text : R.color.text_secondary);
        reg.setGravity(Gravity.START);
        reg.setPadding(0, Ui.dp(c, 3), 0, 0);
        texts.addView(reg);
        card.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // 收藏 / Bookmark
        ImageButton bookmark = new ImageButton(c);
        boolean on = e.bookmarked;
        bookmark.setImageResource(on ? R.drawable.ic_bookmark_filled : R.drawable.ic_bookmark);
        bookmark.setBackgroundResource(R.drawable.bg_circle);
        Ui.tintBackground(bookmark, on ? R.color.rarity_legendary_bg : R.color.background);
        Ui.tint(bookmark, on ? R.color.rarity_legendary : R.color.text_secondary);
        int bp = Ui.dp(c, 11);
        bookmark.setPadding(bp, bp, bp, bp);
        bookmark.setContentDescription((on ? "取消收藏 " : "收藏 ") + e.name);
        bookmark.setOnClickListener(v -> toggleBookmark(e));
        card.addView(bookmark, new LinearLayout.LayoutParams(Ui.dp(c, 44), Ui.dp(c, 44)));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 10);
        card.setLayoutParams(lp);
        return card;
    }

    private void toggleBookmark(EventSummary e) {
        if (!online) {
            e.bookmarked = !e.bookmarked;
            render();
            return;
        }
        BookmarkRequest r = new BookmarkRequest();
        r.bookmarked = !e.bookmarked;
        ApiCalls.send(api.bookmark(e.id, r), requireContext(), this::isAdded, detail -> {
            e.bookmarked = detail.bookmarked;
            render();
            ApiCalls.toast(requireContext(), detail.bookmarked ? "已收藏，報名截止前會提醒你" : "已取消收藏");
        }, null);
    }

    private TextView centered(String s, int sp, boolean bold, int colorRes) {
        TextView t = new TextView(requireContext());
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Ui.color(requireContext(), colorRes));
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        if (bold) {
            t.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return t;
    }
}
