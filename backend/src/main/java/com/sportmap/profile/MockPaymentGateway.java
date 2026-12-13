package com.sportmap.profile;

import java.time.YearMonth;
import java.util.UUID;

import org.springframework.stereotype.Component;

/**
 * 模擬金流：不連任何銀行、不會真的扣款，用測試卡號決定成功或失敗。
 * Mock payment gateway: talks to no bank and charges nothing; test card numbers decide the outcome.
 *
 * 測試卡號（和 Stripe 測試卡相同的慣例）/ Test cards, following Stripe's test-card convention:
 *   4242 4242 4242 4242 → 成功 / succeeds
 *   4000 0000 0000 0002 → 卡片被拒 / declined
 *   4000 0000 0000 9995 → 餘額不足 / insufficient funds
 *   其他通過 Luhn 檢查的卡號 → 成功 / any other Luhn-valid number succeeds
 * 卡號只拿來判斷結果，不會存，只留品牌與末四碼。
 * The card number is only used to pick the outcome; only brand and last four digits are kept.
 *
 * 之後要換成綠界或藍新測試環境，只要改這個類別 / To switch to ECPay or NewebPay sandbox later, replace this class.
 */
@Component
public class MockPaymentGateway {

    /** 扣款結果 / Charge result */
    public record Result(boolean success, String transactionId, String cardBrand, String cardLast4,
                         String failureReason) {
    }

    /** 第一次付款：檢查卡片 / First charge: checks the card */
    public Result charge(int amountTwd, String cardNumber, int expMonth, int expYear, String cvc) {
        String digits = cardNumber == null ? "" : cardNumber.replaceAll("[\\s-]", "");
        String txn = "MOCK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        if (!digits.matches("\\d{13,19}") || !luhn(digits)) {
            return new Result(false, txn, null, null, "卡號不正確");
        }
        String brand = brand(digits);
        String last4 = digits.substring(digits.length() - 4);
        if (expMonth < 1 || expMonth > 12 || YearMonth.of(normalizeYear(expYear), expMonth).isBefore(YearMonth.now())) {
            return new Result(false, txn, brand, last4, "卡片已過期");
        }
        if (cvc == null || !cvc.matches("\\d{3,4}")) {
            return new Result(false, txn, brand, last4, "安全碼不正確");
        }
        if (digits.equals("4000000000000002")) {
            return new Result(false, txn, brand, last4, "卡片被拒絕，請改用其他卡片");
        }
        if (digits.equals("4000000000009995")) {
            return new Result(false, txn, brand, last4, "餘額不足");
        }
        return new Result(true, txn, brand, last4, null);
    }

    /** 自動續訂：用已存的卡（模擬一律成功）/ Renewal with the saved card; always succeeds in the mock */
    public Result chargeSavedCard(int amountTwd, String cardBrand, String cardLast4) {
        String txn = "MOCK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return new Result(true, txn, cardBrand, cardLast4, null);
    }

    private static int normalizeYear(int year) {
        return year < 100 ? 2000 + year : year;
    }

    private static String brand(String digits) {
        if (digits.startsWith("4")) {
            return "VISA";
        }
        if (digits.matches("^5[1-5].*") || digits.matches("^2[2-7].*")) {
            return "MASTERCARD";
        }
        if (digits.startsWith("35")) {
            return "JCB";
        }
        return "CARD";
    }

    static boolean luhn(String digits) {
        int sum = 0;
        boolean twice = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (twice) {
                d *= 2;
                if (d > 9) {
                    d -= 9;
                }
            }
            sum += d;
            twice = !twice;
        }
        return sum % 10 == 0;
    }
}
