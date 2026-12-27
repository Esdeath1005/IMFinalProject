package com.sportmap.app.footprint;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.sportmap.app.R;
import com.sportmap.app.common.ui.SegmentGroup;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.stats.StatsFragment;
import com.sportmap.app.wish.WishlistFragment;

/**
 * 足跡分頁：上方「日誌／統計／願望」切換，日誌是工作包 E 的時間軸，統計是工作包 F 的儀表板，願望是第 3 份的願望清單。
 * Footprints tab: a "Journal / Stats / Wishes" switch; Journal is package E's timeline, Stats is package F's
 * dashboard and Wishes is share 3's wish list.
 */
public class FootprintsFragment extends Fragment {

    private static final String STATE_TAB = "tab";

    private int tab;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_footprints, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        tab = savedInstanceState == null ? 0 : savedInstanceState.getInt(STATE_TAB);
        LinearLayout segment = view.findViewById(R.id.segment);
        new SegmentGroup(segment, new String[]{"日誌", "統計", "願望"}, tab, this::show);
        // 維持原本切換器的高度與 id（各份的測試用 segment_left、segment_right 切換）
        // Keep the old switch's height and ids; other shares' tests tap segment_left and segment_right
        segment.getChildAt(0).setId(R.id.segment_left);
        segment.getChildAt(1).setId(R.id.segment_right);
        for (int i = 0; i < segment.getChildCount(); i++) {
            segment.getChildAt(i).getLayoutParams().height = Ui.dp(requireContext(), 30);
        }
        if (savedInstanceState == null) {
            show(0);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_TAB, tab);
    }

    // 0 = 日誌時間軸、1 = 統計儀表板、2 = 願望清單 / 0 = journal timeline, 1 = stats dashboard, 2 = wish list
    private void show(int position) {
        tab = position;
        Fragment child = position == 0 ? new TimelineFragment()
                : position == 1 ? new StatsFragment() : new WishlistFragment();
        getChildFragmentManager()
                .beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.footprints_container, child)
                .commit();
    }
}
