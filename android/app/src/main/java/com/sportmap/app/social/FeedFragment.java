package com.sportmap.app.social;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.sportmap.app.R;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.social.api.ApiCalls;
import com.sportmap.app.social.api.SocialApi;
import com.sportmap.app.social.api.SocialModels.ChallengeView;
import com.sportmap.app.social.api.SocialModels.PostView;
import com.sportmap.app.social.api.SocialModels.TextRequest;

import java.util.ArrayList;
import java.util.List;

/**
 * 畫面 9 社群動態（工作包 H，功能 #25）：團體挑戰進度卡、發動態、好友動態（點亮地點、新徽章、揪團、日誌），
 * 可以「加油」和留言。資料來自後端 GET /api/feed；連不到後端時顯示示範資料，按鈕只在手機上模擬。
 *
 * Screen 9: social feed (work package H, feature #25): the group-challenge card, a post box and friend posts
 * that can be cheered and commented on. Data comes from GET /api/feed; when the backend is unreachable the
 * demo data is shown and buttons only act locally.
 */
public class FeedFragment extends Fragment {

    private final SocialApi api = ApiClient.create(SocialApi.class);

    private LinearLayout list;
    private List<PostView> posts = SocialDemo.posts();
    private ChallengeView featured = SocialDemo.challenges().get(0);
    private boolean online = false;   // 資料是否來自後端 / Whether the data came from the backend

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_list, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        list = view.findViewById(R.id.list);
        render();
    }

    @Override
    public void onResume() {
        super.onResume();
        load();   // 從揪團、賽事頁回來時也重新整理 / Refresh when returning from other screens too
    }

    // 向後端拿動態與主挑戰 / Load posts and the featured challenge from the backend
    private void load() {
        ApiCalls.send(api.feed(), requireContext(), this::isAdded, result -> {
            posts = result;
            online = true;
            render();
        }, () -> ApiCalls.offline(requireContext()));
        ApiCalls.send(api.challenges(), requireContext(), this::isAdded, result -> {
            for (ChallengeView c : result) {
                if (c.featured) {
                    featured = c;
                    render();
                }
            }
        }, null);
    }

    private void render() {
        list.removeAllViews();
        list.addView(challengeCard());
        list.addView(composer());
        for (int i = 0; i < posts.size(); i++) {
            list.addView(post(i));
        }
    }

    // 團體挑戰進度卡，點了切到「挑戰」分頁 / Challenge progress card; tapping opens the challenge tab
    private View challengeCard() {
        Context c = requireContext();
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_dark_card);
        int p = Ui.dp(c, 16);
        card.setPadding(p, Ui.dp(c, 14), p, Ui.dp(c, 14));
        card.setClickable(true);
        card.setOnClickListener(v -> ((SocialFragment) requireParentFragment()).selectTab(3));

        LinearLayout top = new LinearLayout(c);
        top.addView(light("團體挑戰 · " + featured.scopeLabel, 12, false, 0.9f), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(light(featured.statusLabel, 12, false, 0.9f));
        card.addView(top);
        TextView title = light(featured.title, 16, true, 1f);
        title.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 8));
        card.addView(title);
        card.addView(progressRow(c, (int) Math.round(featured.current), featured.target, true));
        return card;
    }

    // 發動態的輸入框 / Box for publishing a new post
    private View composer() {
        Context c = requireContext();
        LinearLayout card = new LinearLayout(c);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        int p = Ui.dp(c, 12);
        card.setPadding(p, Ui.dp(c, 6), p, Ui.dp(c, 6));
        card.addView(Ui.avatar(c, "我", ApiCalls.color(SocialDemo.member("我").avatarColor), 32, 0));
        EditText input = new EditText(c);
        input.setHint("分享今天的運動…");
        input.setTextSize(14);
        input.setBackground(null);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setPadding(Ui.dp(c, 10), Ui.dp(c, 8), Ui.dp(c, 8), Ui.dp(c, 8));
        card.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        MaterialButton send = (MaterialButton) LayoutInflater.from(c).inflate(R.layout.item_primary_button, card, false);
        send.setText("發佈");
        send.setMinWidth(0);
        send.setMinimumWidth(0);
        send.setPadding(Ui.dp(c, 16), 0, Ui.dp(c, 16), 0);
        send.setOnClickListener(v -> publish(input));
        card.addView(send, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(c, 40)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 12);
        card.setLayoutParams(lp);
        return card;
    }

    private void publish(EditText input) {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) {
            ApiCalls.toast(requireContext(), "先寫點內容再發佈");
            return;
        }
        if (!online) {
            ApiCalls.toast(requireContext(), "示範模式：後端連上後才會真的發佈");
            return;
        }
        ApiCalls.send(api.publish(new TextRequest(text)), requireContext(), this::isAdded, created -> {
            List<PostView> next = new ArrayList<>();
            next.add(created);
            next.addAll(posts);
            posts = next;
            render();
            ApiCalls.toast(requireContext(), "已發佈，好友會在動態看到");
        }, null);
    }

    /** 單純的進度條（不含數字）/ A plain progress bar without a count */
    static ProgressBar progressBar(Context c, int value, int max, boolean dark) {
        ProgressBar bar = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        bar.setProgressDrawable(c.getDrawable(R.drawable.bg_progress));
        bar.setMax(max);
        bar.setProgress(value);
        if (dark) {
            bar.setProgressTintList(ColorStateList.valueOf(Ui.color(c, R.color.surface)));
            bar.setProgressBackgroundTintList(ColorStateList.valueOf(0x40FFFDF8));
        }
        bar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 8)));
        return bar;
    }

    /** 進度條＋數字；dark=true 用在深色卡片上 / Progress bar with a count; dark=true on dark cards */
    static LinearLayout progressRow(Context c, int value, int max, boolean dark) {
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(progressBar(c, value, max, dark), new LinearLayout.LayoutParams(0, Ui.dp(c, 8), 1f));
        TextView count = new TextView(c);
        count.setText(value + " / " + max);
        count.setTextSize(14);
        count.setTypeface(Typeface.DEFAULT_BOLD);
        count.setTextColor(Ui.color(c, dark ? R.color.text_on_dark : R.color.text_primary));
        count.setPadding(Ui.dp(c, 10), 0, 0, 0);
        row.addView(count);
        return row;
    }

    private TextView light(String s, int sp, boolean bold, float alpha) {
        TextView t = new TextView(requireContext());
        t.setText(s);
        t.setTextSize(sp);
        t.setAlpha(alpha);
        t.setTextColor(Ui.color(requireContext(), R.color.text_on_dark));
        if (bold) {
            t.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return t;
    }

    private View post(int index) {
        Context c = requireContext();
        PostView p = posts.get(index);
        View item = LayoutInflater.from(c).inflate(R.layout.item_post, list, false);
        LinearLayout author = item.findViewById(R.id.row_author);
        author.addView(Ui.avatar(c, p.author.name, ApiCalls.color(p.author.avatarColor), 40, 0), 0);

        String action = p.action == null || p.action.isEmpty() ? "分享了動態" : p.action;
        SpannableStringBuilder line = new SpannableStringBuilder(p.author.name + " " + action);
        line.setSpan(new StyleSpan(Typeface.BOLD), 0, p.author.name.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ((TextView) item.findViewById(R.id.text_action)).setText(line);
        ((TextView) item.findViewById(R.id.text_when)).setText(p.when);
        ((TextView) item.findViewById(R.id.text_body)).setText(p.body);

        FrameLayout attachment = item.findViewById(R.id.frame_attachment);
        String type = p.attachment == null ? "NONE" : p.attachment;
        if (type.startsWith("PHOTO")) {
            attachment.addView(photo(type));
        } else if ("BADGE".equals(type)) {
            attachment.addView(badgeCard(p));
        } else if ("GROUP".equals(type) && p.groupId != null) {
            attachment.addView(groupCard(p));
        }

        MaterialButton cheer = item.findViewById(R.id.btn_cheer);
        MaterialButton comment = item.findViewById(R.id.btn_comment);
        comment.setText("留言 " + p.comments);
        comment.setOnClickListener(v -> openComments(p));
        renderCheer(cheer, p);
        cheer.setOnClickListener(v -> toggleCheer(p));
        return item;
    }

    // 加油：連得到後端就存到資料庫，否則只在手機上切換 / Cheer: saved on the backend, or toggled locally offline
    private void toggleCheer(PostView p) {
        if (!online) {
            p.cheeredByMe = !p.cheeredByMe;
            p.cheers += p.cheeredByMe ? 1 : -1;
            render();
            return;
        }
        ApiCalls.send(p.cheeredByMe ? api.uncheer(p.id) : api.cheer(p.id), requireContext(), this::isAdded,
                updated -> replace(updated), null);
    }

    private void replace(PostView updated) {
        for (int i = 0; i < posts.size(); i++) {
            if (posts.get(i).id == updated.id) {
                posts.set(i, updated);
            }
        }
        render();
    }

    // 加油：按了變綠底實心愛心 / Cheer: green background and filled heart once pressed
    private void renderCheer(MaterialButton cheer, PostView p) {
        Context c = requireContext();
        boolean on = p.cheeredByMe;
        cheer.setText("加油 " + p.cheers);
        cheer.setIconResource(on ? R.drawable.ic_heart_filled : R.drawable.ic_heart);
        int ink = Ui.color(c, on ? R.color.forest_dark : R.color.text_primary);
        cheer.setIconTint(ColorStateList.valueOf(ink));
        cheer.setTextColor(ink);
        cheer.setBackgroundTintList(ColorStateList.valueOf(Ui.color(c, on ? R.color.sage : R.color.surface)));
        cheer.setContentDescription((on ? "已加油，" : "加油，") + p.cheers + " 人");
    }

    // 留言視窗 / Comment dialog
    private void openComments(PostView p) {
        Context c = requireContext();
        CommentDialog[] holder = new CommentDialog[1];
        holder[0] = CommentDialog.show(c, p.author.name + " 的動態", text -> {
            if (!online) {
                ApiCalls.toast(c, "示範模式：後端連上後才會真的留言");
                return;
            }
            ApiCalls.send(api.comment(p.id, new TextRequest(text)), c, this::isAdded, comments -> {
                holder[0].showComments(comments);
                p.comments = comments.size();
                render();
            }, null);
        });
        if (!online) {
            holder[0].showComments(SocialDemo.comments());
            return;
        }
        ApiCalls.send(api.comments(p.id), c, this::isAdded, holder[0]::showComments,
                () -> holder[0].showMessage("留言載入失敗"));
    }

    private View photo(String type) {
        Context c = requireContext();
        ImageView image = new ImageView(c);
        image.setImageResource("PHOTO_SEA".equals(type) ? R.drawable.photo_sea : R.drawable.photo_peak);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setBackgroundResource(R.drawable.bg_photo);
        image.setClipToOutline(true);
        image.setContentDescription("動態照片");
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 150));
        lp.topMargin = Ui.dp(c, 10);
        image.setLayoutParams(lp);
        return image;
    }

    // 新徽章卡（傳說用金色）/ New-badge card (legendary in gold)
    private View badgeCard(PostView p) {
        Context c = requireContext();
        LinearLayout card = new LinearLayout(c);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(Ui.rounded(Ui.color(c, R.color.rarity_legendary_bg), Ui.dp(c, 12)));
        int pad = Ui.dp(c, 12);
        card.setPadding(pad, pad, pad, pad);
        ImageView icon = new ImageView(c);
        icon.setImageResource(p.badgeName != null && p.badgeName.contains("騎") ? R.drawable.ic_bike : R.drawable.ic_flag);
        icon.setBackgroundResource(R.drawable.bg_circle);
        Ui.tintBackground(icon, R.color.surface);
        Ui.tint(icon, R.color.rarity_legendary);
        int ip = Ui.dp(c, 10);
        icon.setPadding(ip, ip, ip, ip);
        card.addView(icon, new LinearLayout.LayoutParams(Ui.dp(c, 44), Ui.dp(c, 44)));
        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(c, 12), 0, 0, 0);
        TextView name = new TextView(c);
        name.setText(p.badgeName == null ? "新徽章" : p.badgeName);
        name.setTextSize(15);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setTextColor(Ui.color(c, R.color.text_primary));
        TextView rarity = new TextView(c);
        rarity.setText(p.badgeNote == null ? "" : p.badgeNote);
        rarity.setTextSize(12);
        rarity.setTextColor(Ui.color(c, R.color.rarity_legendary));
        texts.addView(name);
        texts.addView(rarity);
        card.addView(texts);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 10);
        card.setLayoutParams(lp);
        return card;
    }

    // 揪團卡，點了進揪團詳情 / Group-up card; opens the group detail
    private View groupCard(PostView p) {
        Context c = requireContext();
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        int pad = Ui.dp(c, 12);
        card.setPadding(pad, pad, pad, pad);
        card.setClickable(true);
        card.setOnClickListener(v -> startActivity(new Intent(c, GroupDetailActivity.class)
                .putExtra(GroupDetailActivity.EXTRA_ID, p.groupId)));
        TextView title = new TextView(c);
        title.setText(p.groupTitle);
        title.setTextSize(15);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Ui.color(c, R.color.text_primary));
        TextView info = new TextView(c);
        info.setText(p.groupInfo);
        info.setTextSize(12);
        info.setTextColor(Ui.color(c, R.color.text_secondary));
        card.addView(title);
        card.addView(info);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 10);
        card.setLayoutParams(lp);
        return card;
    }
}
