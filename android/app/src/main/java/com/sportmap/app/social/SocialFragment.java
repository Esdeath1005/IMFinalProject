package com.sportmap.app.social;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.tabs.TabLayout;
import com.sportmap.app.R;

/**
 * 社群分頁（工作包 H）：動態、排行榜、揪團、挑戰四個子分頁。
 * Social tab (work package H) with four sub-tabs: feed, leaderboard, group-ups and challenges.
 */
public class SocialFragment extends Fragment {

    private TabLayout tabs;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_social, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        tabs = view.findViewById(R.id.social_tabs);
        for (String label : new String[]{"動態", "排行榜", "揪團", "挑戰"}) {
            tabs.addTab(tabs.newTab().setText(label));
        }
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                show(tab.getPosition());
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
        // 右上角加好友（畫面 36）/ Add friends at the top right (screen 36)
        view.findViewById(R.id.btn_add_friend).setOnClickListener(v ->
                startActivity(new android.content.Intent(requireContext(), AddFriendActivity.class)));
        if (savedInstanceState == null) {
            show(0);
        }
    }

    /** 切到某個子分頁（動態裡的卡片也會用）/ Switch to a sub-tab (also used by cards in the feed) */
    public void selectTab(int position) {
        TabLayout.Tab tab = tabs.getTabAt(position);
        if (tab != null) {
            tab.select();
        }
    }

    private void show(int position) {
        Fragment child;
        switch (position) {
            case 1: child = new LeaderboardFragment(); break;
            case 2: child = new GroupsFragment(); break;
            case 3: child = new ChallengeFragment(); break;
            default: child = new FeedFragment(); break;
        }
        getChildFragmentManager()
                .beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.social_container, child)
                .commit();
    }
}
