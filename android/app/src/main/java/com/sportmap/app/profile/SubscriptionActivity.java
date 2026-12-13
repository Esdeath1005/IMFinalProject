package com.sportmap.app.profile;

import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.sportmap.app.R;
import com.sportmap.app.common.network.Api;
import com.sportmap.app.common.network.ApiClient;
import com.sportmap.app.common.network.Session;
import com.sportmap.app.common.ui.Rows;
import com.sportmap.app.common.ui.SimplePageActivity;
import com.sportmap.app.common.ui.Ui;
import com.sportmap.app.profile.ProfileModels.Payment;
import com.sportmap.app.profile.ProfileModels.Plan;
import com.sportmap.app.profile.ProfileModels.Subscription;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 設定 → 訂閱與付款（工作包 B）：目前方案、續訂日期、取消／恢復自動續訂、升級（模擬金流，不會真的扣款）、付款紀錄。
 * 測試卡號：4242 4242 4242 4242 成功、4000 0000 0000 0002 被拒、4000 0000 0000 9995 餘額不足。
 *
 * Settings → subscription (work package B): current plan, renewal date, cancel or resume, upgrade through a mock
 * gateway (no real charge) and payment history.
 */
public class SubscriptionActivity extends SimplePageActivity {

    private final ProfileApi api = ApiClient.create(ProfileApi.class);

    private LinearLayout currentCard;
    private LinearLayout plansBox;
    private LinearLayout paymentsCard;
    private Subscription current;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setPageTitle("訂閱與付款");

        addSection(content, "目前方案").setPadding(0, Ui.dp(this, 4), 0, 0);
        currentCard = Rows.card(this);
        currentCard.setId(R.id.card_current_plan);
        content.addView(currentCard);

        addSection(content, "方案");
        plansBox = new LinearLayout(this);
        plansBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(plansBox);
        content.addView(Pages.note(this, "打卡、足跡、徽章、排行榜永遠免費。專題展示使用模擬金流，不會真的扣款。"));

        addSection(content, "付款紀錄");
        paymentsCard = Rows.card(this);
        paymentsCard.setId(R.id.card_payments);
        content.addView(paymentsCard);

        load();
    }

    private void load() {
        if (!Session.isSignedIn()) {
            renderCurrent(null);
            Pages.actionRow(paymentsCard, "登入後才看得到付款紀錄", R.color.text_secondary, v -> { });
        } else {
            Api.call(api.subscription(), this, s -> {
                current = s;
                renderCurrent(s);
                // 知道目前方案後再畫方案卡，才能標出「目前方案」/ Draw plans after knowing the current one
                Api.call(api.plans(), this, this::renderPlans, e -> { });
            }, Api.toast(this));
            Api.call(api.payments(), this, this::renderPayments, Api.toast(this));
            return;
        }
        Api.call(api.plans(), this, this::renderPlans, e -> { });
    }

    private void renderCurrent(@Nullable Subscription s) {
        currentCard.removeAllViews();
        currentCard.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        boolean pro = s != null && !"FREE".equals(s.plan);
        TextView name = text(s == null ? "免費方案" : s.planName, 20, true, R.color.text_primary);
        name.setId(R.id.text_plan_name);
        currentCard.addView(name);
        String detail;
        if (!pro) {
            detail = "可以隨時升級 Pro，解鎖原圖上傳、更多隱私區域與離線地圖。";
        } else if ("CANCELED".equals(s.status)) {
            detail = "已取消自動續訂，Pro 功能可以用到 " + Pages.date(s.currentPeriodEnd) + "。";
        } else if ("PAST_DUE".equals(s.status)) {
            detail = "續訂扣款失敗，請更新付款方式。";
        } else {
            detail = "下次續訂：" + Pages.date(s.nextBillingAt) + "（" + s.cardBrand + " 末四碼 " + s.cardLast4 + "）";
        }
        TextView d = text(detail, 13, false, R.color.text_secondary);
        d.setLineSpacing(Ui.dp(this, 2), 1f);
        currentCard.addView(d, matchWrap(4));
        if (pro) {
            boolean canceled = "CANCELED".equals(s.status);
            MaterialButton action = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            action.setId(R.id.btn_cancel_subscription);
            action.setText(canceled ? "恢復自動續訂" : "取消訂閱");
            action.setTextColor(Ui.color(this, canceled ? R.color.forest : R.color.status_backfill_text));
            action.setStrokeColorResource(R.color.border);
            action.setCornerRadius(Ui.dp(this, 20));
            action.setOnClickListener(v -> {
                if (canceled) {
                    Api.call(api.resumeSubscription(), this, r -> {
                        Pages.saved(this);
                        load();
                    }, Api.toast(this));
                } else {
                    Pages.confirm(this, "取消訂閱", "取消後不會再自動續訂，Pro 功能可以用到 " + Pages.date(s.currentPeriodEnd)
                            + "，之後回到免費方案，你的打卡與足跡都還在。", "取消訂閱", () ->
                            Api.call(api.cancelSubscription(), this, r -> {
                                Toast.makeText(this, "已取消自動續訂", Toast.LENGTH_SHORT).show();
                                load();
                            }, Api.toast(this)));
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 42));
            lp.topMargin = Ui.dp(this, 10);
            currentCard.addView(action, lp);
        }
    }

    private void renderPlans(List<Plan> plans) {
        plansBox.removeAllViews();
        for (Plan p : plans) {
            if (p.priceTwd == 0) {
                continue;
            }
            LinearLayout card = Rows.card(this);
            card.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
            LinearLayout head = new LinearLayout(this);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.addView(text(p.name, 16, true, R.color.text_primary), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            head.addView(text("NT$" + p.priceTwd + ("YEAR".equals(p.billingPeriod) ? " / 年" : " / 月"), 16, true, R.color.forest_dark));
            card.addView(head);
            if ("YEAR".equals(p.billingPeriod)) {
                card.addView(text("約等於 10 個月的價錢", 12, false, R.color.text_secondary));
            }
            StringBuilder f = new StringBuilder();
            for (String feature : p.features) {
                if (feature.startsWith("免費方案")) {
                    continue;
                }
                f.append(f.length() > 0 ? "\n" : "").append("✓ ").append(feature);
            }
            TextView features = text(f.toString(), 13, false, R.color.text_primary);
            features.setLineSpacing(Ui.dp(this, 3), 1f);
            card.addView(features, matchWrap(8));
            boolean mine = current != null && p.code.equals(current.plan) && "ACTIVE".equals(current.status);
            MaterialButton choose = (MaterialButton) getLayoutInflater().inflate(R.layout.item_primary_button, card, false);
            choose.setText(mine ? "目前方案" : "選擇這個方案");
            choose.setEnabled(!mine);
            choose.setOnClickListener(v -> checkout(p));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 46));
            lp.topMargin = Ui.dp(this, 12);
            card.addView(choose, lp);
            plansBox.addView(card);
        }
    }

    // 輸入卡號（模擬金流）/ Card form (mock gateway)
    private void checkout(Plan plan) {
        if (!Pages.requireSignIn(this)) {
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        box.setPadding(p, Ui.dp(this, 8), p, 0);
        TextInputLayout number = field("卡號", InputType.TYPE_CLASS_NUMBER, "4242 4242 4242 4242");
        LinearLayout row = new LinearLayout(this);
        TextInputLayout expiry = field("到期 MM/YY", InputType.TYPE_CLASS_TEXT, "12/30");
        TextInputLayout cvc = field("安全碼", InputType.TYPE_CLASS_NUMBER, "123");
        row.addView(expiry, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        clp.setMarginStart(Ui.dp(this, 10));
        row.addView(cvc, clp);
        box.addView(number);
        box.addView(row, matchWrap(8));
        box.addView(Pages.note(this, "模擬金流測試卡：\n4242 4242 4242 4242 成功\n4000 0000 0000 0002 被拒\n4000 0000 0000 9995 餘額不足"));
        new MaterialAlertDialogBuilder(this)
                .setTitle(plan.name + " · NT$" + plan.priceTwd)
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("付款", (d, w) -> {
                    String[] mmYy = textOf(expiry).split("/");
                    int month = 0;
                    int year = 0;
                    try {
                        month = Integer.parseInt(mmYy[0].trim());
                        year = Integer.parseInt(mmYy[1].trim());
                    } catch (RuntimeException ignored) {
                        // 格式錯誤交給後端回報 / Let the backend report a bad format
                    }
                    Map<String, Object> body = new HashMap<>();
                    body.put("plan", plan.code);
                    body.put("cardNumber", textOf(number));
                    body.put("expMonth", month);
                    body.put("expYear", year);
                    body.put("cvc", textOf(cvc));
                    Api.call(api.checkout(body), this, s -> {
                        new MaterialAlertDialogBuilder(this)
                                .setTitle("升級成功")
                                .setMessage("已經是 " + s.planName + " 了！下次續訂：" + Pages.date(s.nextBillingAt))
                                .setPositiveButton("好", null)
                                .show();
                        load();
                    }, e -> {
                        Toast.makeText(this, e.message, Toast.LENGTH_LONG).show();
                        load();
                    });
                })
                .show();
    }

    private void renderPayments(List<Payment> payments) {
        paymentsCard.removeAllViews();
        if (payments.isEmpty()) {
            Pages.actionRow(paymentsCard, "還沒有付款紀錄", R.color.text_secondary, v -> { });
            return;
        }
        for (Payment p : payments) {
            if (paymentsCard.getChildCount() > 0) {
                Rows.addDivider(paymentsCard);
            }
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            String kind = "RENEWAL".equals(p.kind) ? "自動續訂" : "訂閱";
            texts.addView(text(p.planName + " · " + kind, 14, false, R.color.text_primary));
            String sub = Pages.dateTime(p.createdAt) + " · " + (p.cardBrand == null ? "" : p.cardBrand + " " + p.cardLast4)
                    + ("FAILED".equals(p.status) ? " · " + p.failureReason : "");
            texts.addView(text(sub, 12, false, R.color.text_secondary));
            row.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            boolean ok = "SUCCEEDED".equals(p.status);
            row.addView(text((ok ? "" : "失敗 ") + "NT$" + p.amountTwd, 14, true, ok ? R.color.text_primary : R.color.status_backfill_text));
            paymentsCard.addView(row);
        }
    }

    private TextInputLayout field(String hint, int inputType, String placeholder) {
        TextInputLayout layout = new TextInputLayout(this, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        layout.setHint(hint);
        layout.setPlaceholderText(placeholder);
        TextInputEditText edit = new TextInputEditText(layout.getContext());
        edit.setInputType(inputType);
        edit.setSingleLine(true);
        layout.addView(edit);
        return layout;
    }

    private static String textOf(TextInputLayout layout) {
        CharSequence s = layout.getEditText() == null ? null : layout.getEditText().getText();
        return s == null ? "" : s.toString().trim();
    }
}
