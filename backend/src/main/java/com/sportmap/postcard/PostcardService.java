package com.sportmap.postcard;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import com.sportmap.auth.User;
import com.sportmap.auth.UserRepository;
import com.sportmap.auth.UsernameRules;
import com.sportmap.checkin.CheckIn;
import com.sportmap.checkin.CheckInMethod;
import com.sportmap.checkin.CheckInRepository;
import com.sportmap.checkin.CheckInService;
import com.sportmap.common.ApiException;
import com.sportmap.gamification.Rarity;
import com.sportmap.place.Place;
import com.sportmap.postcard.PostcardView.Delivered;
import com.sportmap.postcard.PostcardView.Envelope;
import com.sportmap.postcard.PostcardView.Person;
import com.sportmap.postcard.PostcardView.Postmark;
import com.sportmap.postcard.PostcardView.Stamp;
import com.sportmap.profile.FriendshipChecker;
import com.sportmap.profile.NotificationService;
import com.sportmap.profile.NotificationType;
import com.sportmap.profile.PrivacyService;
import com.sportmap.trip.weather.HourForecast;
import com.sportmap.trip.weather.WeatherForecast;
import com.sportmap.trip.weather.WeatherService;

/**
 * 寄明信片、送達、讀取的規則。所有檢查都在後端做。時間由呼叫的人傳入，測試才能指定時間。
 * The rules for sending, delivering and reading postcards, all checked here. Callers pass the time so tests can choose it.
 */
@Service
public class PostcardService {

    static final Duration SEND_WINDOW = Duration.ofHours(2);           // 打卡後多久內能寄 / How long after the check-in
    static final Duration PHOTO_BEFORE_CHECK_IN = Duration.ofMinutes(30);
    // 手機時鐘可能比後端快一點 / A phone's clock may run slightly ahead of the backend's
    static final Duration CLOCK_TOLERANCE = Duration.ofMinutes(5);

    private final PostcardRepository postcards;
    private final PostcardPhotos photos;
    private final CheckInRepository checkIns;
    private final UserRepository users;
    private final FriendshipChecker friendships;
    private final PrivacyService privacy;
    private final NotificationService notifications;
    private final WeatherService weather;
    private final TransactionTemplate transaction;

    public PostcardService(PostcardRepository postcards, PostcardPhotos photos, CheckInRepository checkIns,
                           UserRepository users, FriendshipChecker friendships, PrivacyService privacy,
                           NotificationService notifications, WeatherService weather,
                           PlatformTransactionManager transactionManager) {
        this.postcards = postcards;
        this.photos = photos;
        this.checkIns = checkIns;
        this.users = users;
        this.friendships = friendships;
        this.privacy = privacy;
        this.notifications = notifications;
        this.weather = weather;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    // ---------- 寄出 / Sending ----------

    /**
     * 寄出一張明信片。查天氣可能要等氣象署好幾秒，所以整個方法不包在交易裡，只有最後存檔才開交易。
     * Sends a postcard. Asking for the weather can take seconds, so only the final save runs in a transaction.
     */
    public PostcardView send(long me, PostcardRequest req, MultipartFile photo, LocalDateTime now) {
        CheckIn checkIn = checkIns.findById(req.checkInId())
                .filter(c -> c.getUserId() == me && c.getMethod() == CheckInMethod.GPS && c.isVerified())
                .orElseThrow(() -> unprocessable("CHECKIN_NOT_ELIGIBLE", "只有自己通過驗證的 GPS 打卡可以寄明信片"));
        Long recipientId = recipient(me, req);

        // 山上網路不穩，App 可能以為沒送到而重送；內容完全一樣就回傳原本那張，不寄第二次
        // On a weak network the app may resend a postcard that did arrive: return the first one instead of a second copy
        Postcard same = findSame(me, req, recipientId);
        if (same != null) {
            return view(same, me);
        }

        if (now.isAfter(checkIn.getCheckedInAt().plus(SEND_WINDOW))) {
            throw unprocessable("SEND_WINDOW_CLOSED", "打卡後 2 小時內才能寄，這次已經超過了");
        }
        checkPhotoOnSite(req, checkIn, now);
        checkReply(me, req, recipientId);

        Place place = checkIn.getPlace();
        Postcard p = new Postcard();
        p.senderUserId = me;
        p.recipientUserId = recipientId;
        p.checkInId = checkIn.getId();
        p.place = place;
        p.deliveryType = req.deliveryType();
        p.deliverAfter = req.deliverAfter();
        p.replyToId = req.replyToId();
        p.message = req.message().trim();
        p.handwriting = req.handwriting();
        p.photoTakenAt = req.photoTakenAt().truncatedTo(ChronoUnit.SECONDS);
        p.photoLatitude = req.photoLatitude();
        p.photoLongitude = req.photoLongitude();
        p.sentAt = now;
        p.deliverAt = req.deliverAfter() == null ? null : req.deliverAfter().arrival(now);
        p.deliveredAt = req.deliveryType() == DeliveryType.FRIEND ? now : null;
        p.photoFile = photos.save(photo);
        try {
            stampPostmark(p, place, now);
            return transaction.execute(status -> {
                Postcard saved = postcards.save(p);
                if (saved.deliveryType == DeliveryType.FRIEND) {
                    notifyFriend(saved);
                }
                return view(saved, me);
            });
        } catch (RuntimeException e) {
            // 沒存成功就不要留下照片 / Do not keep the photo when nothing was saved
            photos.delete(p.photoFile);
            throw e;
        }
    }

    // 檢查寄法需要的欄位，回傳收件人 / Checks the fields each delivery type needs and returns the recipient
    private Long recipient(long me, PostcardRequest req) {
        return switch (req.deliveryType()) {
            case SHELF -> throw ApiException.badRequest("DELIVERY_TYPE_NOT_OPEN", "「留在山上」還沒開放");
            case SELF -> {
                if (req.deliverAfter() == null) {
                    throw ApiException.badRequest("DELIVER_AFTER_REQUIRED", "請選什麼時候送達");
                }
                if (req.recipientUsername() != null || req.replyToId() != null) {
                    throw ApiException.badRequest("RECIPIENT_NOT_ALLOWED", "寄給未來的自己時不能選收件人或回信");
                }
                yield me;
            }
            case FRIEND -> {
                if (req.deliverAfter() != null) {
                    throw ApiException.badRequest("DELIVER_AFTER_NOT_ALLOWED", "寄給朋友會馬上送達，不能選送達時間");
                }
                if (req.recipientUsername() == null || req.recipientUsername().isBlank()) {
                    throw ApiException.badRequest("RECIPIENT_REQUIRED", "請選一位好友");
                }
                // 找不到人、不是好友、被封鎖都回同一個訊息 / Unknown, not a friend and blocked all give the same answer
                yield users.findByUsername(UsernameRules.normalize(req.recipientUsername()))
                        .filter(u -> canSendTo(me, u))
                        .map(User::getId)
                        .orElseThrow(() -> ApiException.forbidden("NOT_FRIENDS", "只能寄給互相加好友的人"));
            }
        };
    }

    private boolean canSendTo(long me, User other) {
        return other.getId() != me && other.getStatus() == User.Status.ACTIVE
                && friendships.areFriends(me, other.getId()) && !privacy.isBlockedEitherWay(me, other.getId());
    }

    private Postcard findSame(long me, PostcardRequest req, Long recipientId) {
        if (req.photoTakenAt() == null) {
            return null;
        }
        LocalDateTime takenAt = req.photoTakenAt().truncatedTo(ChronoUnit.SECONDS);
        return postcards.findByCheckInId(req.checkInId()).stream()
                .filter(p -> p.sentBy(me) && p.deliveryType == req.deliveryType()
                        && Objects.equals(p.recipientUserId, recipientId) && p.deliverAfter == req.deliverAfter()
                        && Objects.equals(p.replyToId, req.replyToId())
                        && p.photoTakenAt.equals(takenAt) && p.message.equals(req.message().trim()))
                .findFirst().orElse(null);
    }

    private static void checkPhotoOnSite(PostcardRequest req, CheckIn checkIn, LocalDateTime now) {
        LocalDateTime takenAt = req.photoTakenAt();
        boolean rightTime = takenAt != null
                && !takenAt.isBefore(checkIn.getCheckedInAt().minus(PHOTO_BEFORE_CHECK_IN))
                && !takenAt.isAfter(now.plus(CLOCK_TOLERANCE));
        Place place = checkIn.getPlace();
        // 寫成「在 200 公尺內」而不是「沒有超過」，座標是 NaN 時才會被擋下
        // Asks "within 200 m" rather than "not beyond it", so that NaN coordinates are refused
        boolean rightPlace = req.photoLatitude() != null && req.photoLongitude() != null
                && CheckInService.distanceMeters(req.photoLatitude(), req.photoLongitude(),
                        place.getLatitude(), place.getLongitude()) <= CheckInService.MAX_DISTANCE_M;
        if (!rightTime || !rightPlace) {
            throw unprocessable("PHOTO_NOT_ON_SITE", "照片要在現場拍，請重拍一張");
        }
    }

    // 只能回自己收到的那張，而且只能回給原寄件人 / Only a postcard you received, and only to the person who sent it
    private void checkReply(long me, PostcardRequest req, Long recipientId) {
        if (req.replyToId() == null) {
            return;
        }
        boolean allowed = postcards.findById(req.replyToId())
                .filter(o -> o.deliveryType == DeliveryType.FRIEND && o.addressedTo(me) && o.sentBy(recipientId))
                .isPresent();
        if (!allowed) {
            throw unprocessable("REPLY_NOT_ALLOWED", "只能回信給寄這張明信片給你的人");
        }
    }

    // 郵戳：沒有真的天氣（示範資料、查不到）就不印 / The postmark; without real weather (demo or none) it is left out
    private void stampPostmark(Postcard p, Place place, LocalDateTime now) {
        p.postmarkPlace = place.getName();
        p.postmarkElevationM = place.getElevationM();
        p.postmarkDesign = PostmarkDesign.of(now.toLocalDate(), place.getElevationM());
        HourForecast current = currentWeather(weather.forecast(place, null, now), now);
        if (current != null) {
            p.postmarkWeather = current.weather();
            p.postmarkTemperature = current.temperature();
        }
    }

    /** 涵蓋現在的那個時段；示範資料或沒有就是 null / The entry covering now, or null for demo data or none */
    static HourForecast currentWeather(WeatherForecast forecast, LocalDateTime now) {
        if (forecast == null || forecast.demo()) {
            return null;
        }
        HourForecast current = null;
        for (HourForecast h : forecast.hours()) {
            boolean covers = !h.time().isAfter(now) && h.time().plusHours(forecast.periodHours()).isAfter(now);
            if (covers && (current == null || h.time().isAfter(current.time()))) {
                current = h;
            }
        }
        return current;
    }

    // ---------- 送達 / Delivery ----------

    /**
     * 送達時間到了的慢遞，回傳送達幾張。排程每分鐘呼叫，讀收件匣時也呼叫；userId 是 null 就檢查所有人。
     * Delivers postcards whose time has come and returns how many. Run every minute and when an inbox is read; a null
     * userId checks everyone.
     */
    @Transactional
    public int deliverDue(LocalDateTime now, Long userId) {
        int delivered = 0;
        for (Postcard p : postcards.findDue(now, userId)) {
            delivered += deliver(p, now);
        }
        for (Postcard p : postcards.findWaitingForVisit(userId)) {
            // 寄出隔天以後的打卡才算，不然當天再打一次卡就送達了
            // Only visits from the next day on count; otherwise a second check-in that day would deliver it
            LocalDateTime nextDay = p.sentAt.toLocalDate().plusDays(1).atStartOfDay();
            if (postcards.visited(p.recipientUserId, p.place.getId(), nextDay, now)) {
                delivered += deliver(p, now);
            }
        }
        return delivered;
    }

    private int deliver(Postcard p, LocalDateTime now) {
        if (postcards.markDelivered(p.id, now) == 0) {
            return 0;
        }
        // NotificationType 還沒有 POSTCARD（第 1 份的檔案），先用 SYSTEM / No POSTCARD type yet (share 1's file); use SYSTEM
        notifications.notify(p.recipientUserId, NotificationType.SYSTEM,
                p.deliverAfter.pastYou() + "，在" + p.postmarkPlace + "寫了一張明信片給你", "打開收件匣看看。", link(p));
        return 1;
    }

    private void notifyFriend(Postcard p) {
        String title = p.postmarkElevationM != null
                ? "你收到一張來自 " + p.postmarkElevationM + " 公尺的明信片"
                : "你收到一張來自" + p.postmarkPlace + "的明信片";
        notifications.notify(p.recipientUserId, NotificationType.FRIEND_ACTIVITY, title,
                "寄件人是" + person(p.senderUserId).displayName() + "。", link(p));
    }

    private static String link(Postcard p) {
        return "sportmap://postcards/" + p.id;
    }

    // ---------- 讀取 / Reading ----------

    @Transactional
    public List<PostcardView> inbox(long me, LocalDateTime now) {
        deliverDue(now, me);
        return received(me);
    }

    @Transactional
    public List<PostcardView> sent(long me, LocalDateTime now) {
        deliverDue(now, me);
        return sentBy(me);
    }

    // 不檢查送達、只讀（匯出資料用）/ Read-only, without the delivery check (for the data export)
    List<PostcardView> received(long me) {
        return postcards.findByRecipientUserIdOrderBySentAtDescIdDesc(me).stream().map(p -> view(p, me)).toList();
    }

    List<PostcardView> sentBy(long me) {
        return postcards.findBySenderUserIdOrderBySentAtDescIdDesc(me).stream().map(p -> view(p, me)).toList();
    }

    /** 打開一張；收件人第一次打開時記錄時間 / Opens one and records the recipient's first opening */
    @Transactional
    public PostcardView open(long me, long id, LocalDateTime now) {
        deliverDue(now, me);
        Postcard p = mine(me, id);
        if (!p.inTransit() && p.openedAt == null && p.addressedTo(me)) {
            p.openedAt = now;
        }
        return view(p, me);
    }

    @Transactional(readOnly = true)
    public byte[] photo(long me, long id) {
        Postcard p = mine(me, id);
        if (p.inTransit()) {
            throw ApiException.forbidden("IN_TRANSIT", "明信片還在運送中，送達後才能看");
        }
        return photos.read(p.photoFile);
    }

    // 只有寄件人和收件人看得到，其他人一律回「找不到」/ Only the two people involved; anyone else gets "not found"
    private Postcard mine(long me, long id) {
        return postcards.findById(id).filter(p -> p.sentBy(me) || p.addressedTo(me))
                .orElseThrow(() -> ApiException.notFound("POSTCARD_NOT_FOUND", "找不到這張明信片"));
    }

    private PostcardView view(Postcard p, long viewer) {
        if (p.inTransit()) {
            return new Envelope(p.id, "IN_TRANSIT", p.deliveryType, p.postmarkPlace, p.sentAt, p.deliverAfter, p.deliverAt);
        }
        Rarity rarity = StampRarity.of(p.place);
        boolean canReply = p.deliveryType == DeliveryType.FRIEND && p.addressedTo(viewer)
                && users.findById(p.senderUserId).filter(u -> canSendTo(viewer, u)).isPresent();
        return new Delivered(p.id, "DELIVERED", p.deliveryType, person(p.senderUserId), person(p.recipientUserId),
                p.message, p.handwriting, "/api/postcards/" + p.id + "/photo",
                new Postmark(p.postmarkPlace, p.postmarkElevationM, p.sentAt.toLocalDate(), p.postmarkWeather,
                        p.postmarkTemperature, p.postmarkDesign),
                new Stamp(p.place.getId(), p.place.getSportType(), rarity, rarity.label()),
                p.sentAt, p.deliveredAt, p.openedAt, p.replyToId, canReply);
    }

    private Person person(Long userId) {
        return users.findById(userId).map(u -> new Person(u.getUsername(), u.getDisplayName(), u.getAvatarUrl()))
                .orElseGet(() -> new Person(null, "已刪除的使用者", null));
    }

    private static ApiException unprocessable(String code, String message) {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, code, message);
    }
}
