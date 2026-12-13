package com.sportmap.auth;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/**
 * 最近 50 封寄出（或模擬寄出）的信與簡訊，存在記憶體。
 * The last 50 emails and text messages sent or simulated, kept in memory.
 *
 * 用途：測試讀驗證碼、展示時在 /api/demo/outbox 看模擬簡訊。後端重開就清空。
 * Used by tests to read codes and by the /api/demo/outbox page to show simulated SMS. Cleared on restart.
 */
@Component
public class DevOutbox {

    private static final int MAX = 50;
    private static final Pattern CODE = Pattern.compile("\\b(\\d{6})\\b");

    /** 一則訊息 / One message */
    public record Message(Instant at, String channel, String to, String subject, String body) {
    }

    private final Deque<Message> messages = new ArrayDeque<>();

    public synchronized void add(String channel, String to, String subject, String body) {
        messages.addFirst(new Message(Instant.now(), channel, to, subject, body));
        while (messages.size() > MAX) {
            messages.removeLast();
        }
    }

    public synchronized List<Message> recent() {
        return new ArrayList<>(messages);
    }

    /** 寄給某人最新一封裡的 6 位數驗證碼 / The 6-digit code in the latest message to a recipient */
    public synchronized Optional<String> latestCode(String to) {
        for (Message m : messages) {
            if (m.to().equalsIgnoreCase(to)) {
                Matcher matcher = CODE.matcher(m.body());
                if (matcher.find()) {
                    return Optional.of(matcher.group(1));
                }
            }
        }
        return Optional.empty();
    }
}
