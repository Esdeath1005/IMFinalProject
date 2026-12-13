package com.sportmap.app.social;

import android.content.Context;
import android.graphics.Typeface;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.sportmap.app.R;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.social.api.ApiCalls;
import com.sportmap.app.social.api.SocialModels.CommentView;

import java.util.List;

/**
 * 動態的留言視窗：上面是留言列表，下面輸入框，按「送出」留言。
 * Comment dialog for a post: the comment list on top, an input box below and a 送出 button.
 */
final class CommentDialog {

    /** 使用者按了送出 / The user pressed 送出 */
    interface OnSend {
        void send(String text);
    }

    private final LinearLayout list;
    private final AlertDialog dialog;

    private CommentDialog(LinearLayout list, AlertDialog dialog) {
        this.list = list;
        this.dialog = dialog;
    }

    static CommentDialog show(Context c, String title, OnSend onSend) {
        int p = Ui.dp(c, 20);
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(p, Ui.dp(c, 8), p, 0);

        LinearLayout list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(c);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 220)));

        EditText input = new EditText(c);
        input.setHint("寫點什麼…");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setTextSize(15);
        root.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog dialog = new MaterialAlertDialogBuilder(c)
                .setTitle(title)
                .setView(root)
                .setNegativeButton("關閉", null)
                .setPositiveButton("送出", null)
                .create();
        CommentDialog d = new CommentDialog(list, dialog);
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String text = input.getText().toString().trim();
            if (text.isEmpty()) {
                ApiCalls.toast(c, "請先輸入留言");
                return;
            }
            input.setText("");
            onSend.send(text);
        }));
        dialog.show();
        d.showMessage("載入中…");
        return d;
    }

    void showMessage(String message) {
        list.removeAllViews();
        TextView t = new TextView(list.getContext());
        t.setText(message);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(Ui.color(list.getContext(), R.color.text_secondary));
        t.setPadding(0, Ui.dp(list.getContext(), 24), 0, 0);
        list.addView(t);
    }

    void showComments(@Nullable List<CommentView> comments) {
        if (comments == null || comments.isEmpty()) {
            showMessage("還沒有留言，來當第一個吧！");
            return;
        }
        list.removeAllViews();
        Context c = list.getContext();
        for (CommentView cv : comments) {
            LinearLayout row = new LinearLayout(c);
            row.setGravity(Gravity.TOP);
            row.setPadding(0, Ui.dp(c, 6), 0, Ui.dp(c, 6));
            row.addView(Ui.avatar(c, cv.author.name, ApiCalls.color(cv.author.avatarColor), 28, 0));
            TextView t = new TextView(c);
            SpannableStringBuilder s = new SpannableStringBuilder(cv.author.name + "  " + cv.body + "\n" + cv.when);
            s.setSpan(new StyleSpan(Typeface.BOLD), 0, cv.author.name.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            t.setText(s);
            t.setTextSize(14);
            t.setTextColor(Ui.color(c, R.color.text_primary));
            t.setPadding(Ui.dp(c, 10), 0, 0, 0);
            row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            list.addView(row);
        }
    }

    boolean isShowing() {
        return dialog.isShowing();
    }
}
