package com.sportmap.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import com.sportmap.common.ApiException;

/**
 * 寄 Email（真的寄，用 Gmail SMTP）與簡訊（模擬，只印在後端畫面）。
 * Sends email for real through SMTP, and simulates text messages by printing them to the console.
 *
 * 沒設 MAIL_USERNAME 時 Email 也改成只印出來，方便組員不設信箱也能開發。
 * Without MAIL_USERNAME, email is printed too, so teammates can develop without a mailbox.
 * 每則訊息都會記進 DevOutbox / Every message is also recorded in DevOutbox.
 */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final ObjectProvider<JavaMailSender> senderProvider;
    private final DevOutbox outbox;
    private final String username;
    private final String from;

    public MailService(ObjectProvider<JavaMailSender> senderProvider, DevOutbox outbox,
                       @Value("${spring.mail.username:}") String username,
                       @Value("${app.mail.from:}") String from) {
        this.senderProvider = senderProvider;
        this.outbox = outbox;
        this.username = username;
        this.from = from == null || from.isBlank() ? username : from;
    }

    /** 是否會真的寄信 / Whether email is really sent */
    public boolean isEmailEnabled() {
        return username != null && !username.isBlank() && senderProvider.getIfAvailable() != null;
    }

    public void sendEmail(String to, String subject, String body) {
        outbox.add("EMAIL", to, subject, body);
        if (!isEmailEnabled()) {
            log.info("\n[模擬寄信 / mock email] 收件 to={}\n主旨 subject={}\n{}\n", to, subject, body);
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom("運動地圖 SportMap <" + from + ">");
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body + "\n\n— 運動地圖 SportMap（這封信由系統自動寄出，請勿直接回覆）");
        try {
            senderProvider.getObject().send(message);
        } catch (MailException e) {
            log.warn("寄信失敗 / Failed to send mail to {}: {}", to, e.getMessage());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "MAIL_FAILED", "信寄不出去，請稍後再試");
        }
    }

    /** 模擬簡訊：不花錢，只印在後端畫面與 /api/demo/outbox / Simulated SMS: printed only, costs nothing */
    public void sendSms(String phone, String body) {
        outbox.add("SMS", phone, null, body);
        log.info("\n[模擬簡訊 / simulated SMS] 手機 to={}\n{}\n", phone, body);
    }
}
