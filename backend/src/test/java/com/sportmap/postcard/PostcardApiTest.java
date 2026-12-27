package com.sportmap.postcard;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.jayway.jsonpath.JsonPath;
import com.sportmap.DemoSignIn;
import com.sportmap.auth.DevOutbox;
import com.sportmap.auth.TestApi;
import com.sportmap.auth.UserRepository;
import com.sportmap.checkin.CheckIn;
import com.sportmap.checkin.CheckInMethod;
import com.sportmap.checkin.CheckInRepository;
import com.sportmap.common.ApiException;
import com.sportmap.gamification.Rarity;
import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;
import com.sportmap.postcard.PostcardView.Delivered;
import com.sportmap.postcard.PostcardView.Envelope;
import com.sportmap.profile.Notification;
import com.sportmap.profile.NotificationService;
import com.sportmap.profile.PrivacyService;
import com.sportmap.trip.weather.HourForecast;
import com.sportmap.trip.weather.WeatherForecast;
import com.sportmap.trip.weather.WeatherService;

import jakarta.servlet.Filter;

/**
 * 明信片的測試，用自己的記憶體資料庫。天氣用假的，不連氣象署。
 * Postcard tests on their own in-memory database, with fake weather instead of the Central Weather Administration.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:postcards;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
        "sportmap.postcard-delivery.enabled=false",
        "app.postcard-photo-dir=target/test-postcard-photos"})
class PostcardApiTest {

    private static final long ME = 1L;
    private static final Path PHOTO_DIR = Path.of("target/test-postcard-photos");
    private static final LocalDateTime CHECK_IN = LocalDateTime.of(2026, 12, 28, 9, 10);
    private static final LocalDateTime SENT = CHECK_IN.plusMinutes(10);

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private PostcardService service;
    @Autowired
    private PostcardRepository postcards;
    @Autowired
    private PostcardAccountData accountData;
    @Autowired
    private CheckInRepository checkIns;
    @Autowired
    private PlaceRepository places;
    @Autowired
    private UserRepository users;
    @Autowired
    private NotificationService notifications;
    @Autowired
    private PrivacyService privacy;
    @Autowired
    private DevOutbox outbox;
    @MockitoBean
    private WeatherService weather;

    private MockMvc asMe;
    private MockMvc anonymous;
    private Place hehuan;
    private long mei;

    @BeforeEach
    void setUp() throws Exception {
        asMe = DemoSignIn.mockMvc(context);
        anonymous = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBeansOfType(Filter.class).values().toArray(new Filter[0])).build();
        postcards.deleteAll();
        checkIns.deleteAll();
        hehuan = place("合歡山主峰");
        mei = users.findByUsername("mei_sea").orElseThrow().getId();
        weather(false);
    }

    // ---------- 寄給朋友 / To a friend ----------

    @Test
    void friendGetsThePostcardAtOnceAndCanReply() throws Exception {
        LocalDateTime now = PostcardController.now();
        long checkIn = checkIn(ME, hehuan, CheckInMethod.GPS, now.minusMinutes(5));
        String json = send(asMe, data(checkIn, "FRIEND", "\"mei_sea\"", null, now.minusMinutes(2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status", is("DELIVERED")))
                .andExpect(jsonPath("$.recipient.username", is("mei_sea")))
                .andExpect(jsonPath("$.canReply", is(false)))
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(json, "$.id");

        MockMvc asMei = signIn("mei_sea");
        asMei.perform(get("/api/postcards/inbox")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].message", is("雲海在腳下")))
                .andExpect(jsonPath("$[0].sender.username", is(users.findById(ME).orElseThrow().getUsername())))
                .andExpect(jsonPath("$[0].stamp.rarity", is("EPIC")))
                .andExpect(jsonPath("$[0].openedAt", nullValue()))
                .andExpect(jsonPath("$[0].canReply", is(true)))
                // 拍照位置不能給別人 / The photo's position must not reach anyone
                .andExpect(content().string(not(containsString("atitude"))));
        Notification notice = notifications.list(mei, true, 0, 1).get(0);
        assertEquals("你收到一張來自 3417 公尺的明信片", notice.getTitle());
        assertEquals("sportmap://postcards/" + id, notice.getLink());

        // 寄件人自己看不算打開，收件人看才算 / The sender looking does not count as opened; the recipient does
        asMe.perform(get("/api/postcards/{id}", id)).andExpect(jsonPath("$.openedAt", nullValue()));
        asMei.perform(get("/api/postcards/{id}", id)).andExpect(jsonPath("$.openedAt", notNullValue()));
        asMe.perform(get("/api/postcards/sent")).andExpect(jsonPath("$[0].openedAt", notNullValue()));

        // 回信要自己先到某個地點打卡 / A reply needs a check-in of one's own
        long theirs = checkIn(mei, place("小琉球浮潛"), CheckInMethod.GPS, now.minusMinutes(5));
        send(asMei, data(theirs, "FRIEND", "\"trail_walker\"", id, now.minusMinutes(2)).replace("24.14", "22.34")
                .replace("121.27", "120.37"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.replyToId", is(id)))
                .andExpect(jsonPath("$.postmark.elevationM", nullValue()));
        assertEquals("你收到一張來自小琉球浮潛的明信片", notifications.list(ME, true, 0, 1).get(0).getTitle());
    }

    @Test
    void onlyTheTwoPeopleInvolvedCanSeeIt() throws Exception {
        Delivered card = (Delivered) sendToMei("只給你看");
        MockMvc stranger = signIn("zhe_run");
        for (String url : List.of("/api/postcards/" + card.id(), card.photoUrl())) {
            anonymous.perform(get(url)).andExpect(status().isUnauthorized());
            stranger.perform(get(url)).andExpect(status().isNotFound());
            asMe.perform(get(url)).andExpect(status().isOk());
        }
        stranger.perform(get("/api/postcards/inbox")).andExpect(jsonPath("$", hasSize(0)));
        String file = postcards.findById(card.id()).orElseThrow().photoFile;
        anonymous.perform(get("/uploads/" + file)).andExpect(status().isNotFound());
    }

    @Test
    void strangersUnknownNamesAndBlockedPeopleGetTheSameAnswer() {
        long c = checkIn(ME, hehuan, CheckInMethod.GPS, CHECK_IN);
        for (String name : List.of("rain_run", "nobody_here", users.findById(ME).orElseThrow().getUsername())) {
            assertRefused("NOT_FRIENDS", friend(c, name, "嗨"), SENT);
        }
        // 封鎖會解除好友，結果一樣（最後復原）/ Blocking ends the friendship, with the same answer
        long bear = users.findByUsername("bear_hike").orElseThrow().getId();
        service.send(ME, friend(c, "bear_hike", "嗨"), photo(), SENT);
        privacy.block(bear, users.findById(ME).orElseThrow().getUsername());
        try {
            assertRefused("NOT_FRIENDS", friend(c, "bear_hike", "再一張"), SENT);
        } finally {
            privacy.unblock(bear, ME);
        }
    }

    // ---------- 寄出的條件 / What may be sent ----------

    @Test
    void onlyMyOwnGpsCheckInWithinTwoHours() {
        long mine = checkIn(ME, hehuan, CheckInMethod.GPS, CHECK_IN);
        assertRefused("CHECKIN_NOT_ELIGIBLE", friend(999_999, "mei_sea", "嗨"), SENT);
        assertRefused("CHECKIN_NOT_ELIGIBLE", friend(checkIn(mei, hehuan, CheckInMethod.GPS, CHECK_IN), "mei_sea", "嗨"), SENT);
        assertRefused("CHECKIN_NOT_ELIGIBLE", friend(checkIn(ME, hehuan, CheckInMethod.PHOTO, CHECK_IN), "mei_sea", "嗨"), SENT);
        assertRefused("CHECKIN_NOT_ELIGIBLE", friend(checkIn(ME, hehuan, CheckInMethod.MANUAL, CHECK_IN), "mei_sea", "嗨"), SENT);

        assertRefused("SEND_WINDOW_CLOSED", friend(mine, "mei_sea", "太晚"), CHECK_IN.plusHours(2).plusSeconds(1));
        service.send(ME, friend(mine, "mei_sea", "剛好"), photo(), CHECK_IN.plusHours(2));
        assertEquals(1, postcards.count());
    }

    @Test
    void photoMustBeTakenOnSite() {
        long c = checkIn(ME, hehuan, CheckInMethod.GPS, CHECK_IN);
        assertRefused("PHOTO_NOT_ON_SITE", request(c, null, 24.14, 121.27), SENT);
        assertRefused("PHOTO_NOT_ON_SITE", request(c, CHECK_IN.minusMinutes(31), 24.14, 121.27), SENT);
        assertRefused("PHOTO_NOT_ON_SITE", request(c, SENT.plusMinutes(6), 24.14, 121.27), SENT);
        assertRefused("PHOTO_NOT_ON_SITE", request(c, CHECK_IN, null, null), SENT);
        assertRefused("PHOTO_NOT_ON_SITE", request(c, CHECK_IN, 24.15, 121.27), SENT);
        assertRefused("PHOTO_NOT_ON_SITE", request(c, CHECK_IN, Double.NaN, Double.NaN), SENT);
        service.send(ME, request(c, CHECK_IN.minusMinutes(30), 24.141, 121.27), photo(), SENT);
    }

    @Test
    void badRequestsAreRefusedAndLeaveNoPhotoBehind() throws Exception {
        long c = checkIn(ME, hehuan, CheckInMethod.GPS, PostcardController.now());
        LocalDateTime taken = PostcardController.now();
        long before = photoCount();
        String ok = data(c, "FRIEND", "\"mei_sea\"", null, taken);
        refused(ok.replace("雲海在腳下", "字".repeat(101)), "VALIDATION_FAILED");
        refused(ok.replace("雲海在腳下", "  "), "VALIDATION_FAILED");
        refused(data(c, "SHELF", "null", null, taken), "DELIVERY_TYPE_NOT_OPEN");
        refused(data(c, "SELF", "null", null, taken), "DELIVER_AFTER_REQUIRED");
        refused(data(c, "FRIEND", "null", null, taken), "RECIPIENT_REQUIRED");
        asMe.perform(multipart("/api/postcards").file(json(ok)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code", is("PHOTO_REQUIRED")));
        asMe.perform(multipart("/api/postcards").file(json(ok))
                        .file(new MockMultipartFile("photo", "a.jpg", "image/jpeg", "<script>".getBytes(StandardCharsets.UTF_8))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code", is("PHOTO_INVALID")));
        assertEquals(before, photoCount());
        assertEquals(0, postcards.count());
    }

    @Test
    void resendingTheSamePostcardDoesNotDuplicateIt() {
        long c = checkIn(ME, hehuan, CheckInMethod.GPS, CHECK_IN);
        Delivered first = (Delivered) service.send(ME, friend(c, "mei_sea", "嗨"), photo(), SENT);
        // 三小時後才連上網重送，仍然是原本那張 / Resent three hours later once back online: still the first one
        Delivered again = (Delivered) service.send(ME, friend(c, "mei_sea", "嗨"), photo(), SENT.plusHours(3));
        assertEquals(first.id(), again.id());
        // 同一次打卡可以寄給別人 / The same check-in may go to someone else too
        service.send(ME, friend(c, "zhe_run", "嗨"), photo(), SENT);
        assertEquals(2, postcards.count());
    }

    @Test
    void replyOnlyToAPostcardIReceivedAndOnlyToItsSender() {
        Delivered card = (Delivered) sendToMei("嗨");
        long theirs = checkIn(mei, hehuan, CheckInMethod.GPS, CHECK_IN);
        long zhe = users.findByUsername("zhe_run").orElseThrow().getId();
        long zhes = checkIn(zhe, hehuan, CheckInMethod.GPS, CHECK_IN);
        String me = users.findById(ME).orElseThrow().getUsername();
        ApiException notTheirs = assertThrows(ApiException.class,
                () -> service.send(zhe, reply(zhes, me, card.id()), photo(), SENT));
        assertEquals("REPLY_NOT_ALLOWED", notTheirs.getCode());
        Delivered reply = (Delivered) service.send(mei, reply(theirs, me, card.id()), photo(), SENT);
        assertEquals(card.id(), reply.replyToId());
    }

    // ---------- 郵戳 / Postmark ----------

    @Test
    void postmarkIsMadeByTheBackendAndNeverChanges() {
        PostcardView.Postmark mark = ((Delivered) sendToMei("嗨")).postmark();
        assertEquals("合歡山主峰", mark.place());
        assertEquals(3417, mark.elevationM());
        assertEquals(SENT.toLocalDate(), mark.date());
        assertEquals("晴", mark.weather());
        assertEquals(3, mark.temperature());
        assertEquals(PostmarkDesign.SNOW, mark.design());
    }

    @Test
    void demoWeatherIsNeverPrinted() {
        weather(true);
        PostcardView.Postmark mark = ((Delivered) sendToMei("嗨")).postmark();
        assertNull(mark.weather());
        assertNull(mark.temperature());
    }

    @Test
    void designAndStampRules() {
        assertEquals(PostmarkDesign.WINTER, PostmarkDesign.of(CHECK_IN.toLocalDate(), 2999));
        assertEquals(PostmarkDesign.WINTER, PostmarkDesign.of(CHECK_IN.toLocalDate(), null));
        assertEquals(PostmarkDesign.SNOW, PostmarkDesign.of(CHECK_IN.toLocalDate().plusMonths(2), 3000));
        assertEquals(PostmarkDesign.SPRING, PostmarkDesign.of(CHECK_IN.toLocalDate().plusMonths(3), 3952));
        assertEquals(PostmarkDesign.SUMMER, PostmarkDesign.of(CHECK_IN.toLocalDate().withMonth(6), 3952));
        assertEquals(PostmarkDesign.AUTUMN, PostmarkDesign.of(CHECK_IN.toLocalDate().withMonth(11), 3952));

        assertEquals(Rarity.LEGENDARY, StampRarity.of(place("玉山主峰")));
        assertEquals(Rarity.EPIC, StampRarity.of(hehuan));
        assertEquals(Rarity.RARE, StampRarity.of(place("小琉球浮潛")));
        assertEquals(Rarity.RARE, StampRarity.of(place("龜山島海泳")));
        assertEquals(Rarity.COMMON, StampRarity.of(place("七星山")));
    }

    @Test
    void currentWeatherIsTheEntryCoveringNow() {
        LocalDateTime six = CHECK_IN.toLocalDate().atTime(6, 0);
        List<HourForecast> hours = List.of(new HourForecast(six, 3, "晴", 0, 1),
                new HourForecast(six.plusHours(12), -2, "多雲", 0, -4));
        WeatherForecast half = new WeatherForecast("", "", "", six, false, 12, null, hours);
        assertEquals("晴", PostcardService.currentWeather(half, six.plusHours(11)).weather());
        assertEquals("多雲", PostcardService.currentWeather(half, six.plusHours(12)).weather());
        assertNull(PostcardService.currentWeather(half, six.minusMinutes(1)));
        assertNull(PostcardService.currentWeather(half, six.plusHours(24)));
    }

    @Test
    void savedPhotoIsShrunkAndHasNoMetadata() throws Exception {
        BufferedImage big = new BufferedImage(3200, 1000, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(big, "jpg", out);
        // 在檔頭後面插入一段 EXIF / Insert an EXIF segment right after the header
        byte[] plain = out.toByteArray();
        byte[] exif = "Exif\0\0SECRET-GPS".getBytes(StandardCharsets.ISO_8859_1);
        ByteArrayOutputStream tagged = new ByteArrayOutputStream();
        tagged.write(plain, 0, 2);
        tagged.write(new byte[]{(byte) 0xFF, (byte) 0xE1, 0, (byte) (exif.length + 2)});
        tagged.write(exif);
        tagged.write(plain, 2, plain.length - 2);

        long c = checkIn(ME, hehuan, CheckInMethod.GPS, CHECK_IN);
        Delivered card = (Delivered) service.send(ME, friend(c, "mei_sea", "嗨"),
                new MockMultipartFile("photo", "a.jpg", "image/jpeg", tagged.toByteArray()), SENT);
        byte[] saved = service.photo(mei, card.id());
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(saved));
        assertEquals(PostcardPhotos.MAX_SIDE, image.getWidth());
        assertEquals(500, image.getHeight());
        assertFalse(new String(saved, StandardCharsets.ISO_8859_1).contains("SECRET-GPS"));
    }

    // ---------- 寄給未來的自己 / To your future self ----------

    @Test
    void slowPostcardHidesItsContentUntilItArrivesOnce() throws Exception {
        long c = checkIn(ME, hehuan, CheckInMethod.GPS, CHECK_IN);
        Envelope envelope = assertInstanceOf(Envelope.class,
                service.send(ME, self(c, DeliverAfter.ONE_YEAR, "秘密內容"), photo(), SENT));
        assertEquals(SENT.plusYears(1), envelope.deliverAt());

        long id = envelope.id();
        assertInstanceOf(Envelope.class, service.inbox(ME, SENT.plusYears(1).minusSeconds(1)).get(0));
        assertInstanceOf(Envelope.class, service.sent(ME, SENT).get(0));
        assertInstanceOf(Envelope.class, service.open(ME, id, SENT));
        assertEquals("IN_TRANSIT", assertThrows(ApiException.class, () -> service.photo(ME, id)).getCode());
        assertFalse(new String(accountData.export(ME).get("sent.json"), StandardCharsets.UTF_8).contains("秘密內容"));
        assertNull(accountData.export(ME).get("photos/" + id + ".jpg"));

        LocalDateTime later = SENT.plusYears(1);
        assertEquals(1, service.deliverDue(later, null));
        assertEquals(0, service.deliverDue(later.plusMinutes(1), null));
        Delivered arrived = assertInstanceOf(Delivered.class, service.inbox(ME, later).get(0));
        assertEquals("秘密內容", arrived.message());
        assertFalse(arrived.canReply());
        assertTrue(service.photo(ME, id).length > 0);
        assertEquals(1, notifications.list(ME, false, 0, 100).stream()
                .filter(n -> ("sportmap://postcards/" + id).equals(n.getLink())
                        && n.getTitle().equals("一年前的你，在合歡山主峰寫了一張明信片給你")).count());
    }

    @Test
    void nextVisitNeedsAVerifiedCheckInThereOnALaterDay() {
        long c = checkIn(ME, hehuan, CheckInMethod.GPS, CHECK_IN);
        Envelope envelope = (Envelope) service.send(ME, self(c, DeliverAfter.NEXT_VISIT, "又來了"), photo(), SENT);
        assertNull(envelope.deliverAt());
        LocalDateTime nextWeek = SENT.plusDays(7);
        checkIn(ME, hehuan, CheckInMethod.GPS, SENT.plusHours(3));        // 同一天 / Same day
        checkIn(ME, place("七星山"), CheckInMethod.GPS, SENT.plusDays(1)); // 別的地點 / Another place
        checkIn(ME, hehuan, CheckInMethod.MANUAL, SENT.plusDays(2));      // 補登 / A backfill
        checkIn(mei, hehuan, CheckInMethod.GPS, SENT.plusDays(3));        // 別人 / Someone else
        assertEquals(0, service.deliverDue(nextWeek, null));
        checkIn(ME, hehuan, CheckInMethod.GPS, SENT.plusDays(6));
        assertEquals(1, service.deliverDue(nextWeek, null));
    }

    @Test
    void fastForwardOnlyDeliversTheCallersOwn() throws Exception {
        LocalDateTime now = PostcardController.now();
        for (long user : new long[]{ME, mei}) {
            long c = checkIn(user, hehuan, CheckInMethod.GPS, now);
            service.send(user, new PostcardRequest(c, DeliveryType.SELF, null, null, "嗨", true, now, 24.14, 121.27,
                    DeliverAfter.ONE_YEAR), photo(), now);
        }
        asMe.perform(post("/api/demo/postcards/fast-forward")).andExpect(status().isOk())
                .andExpect(jsonPath("$.delivered", is(1)));
        asMe.perform(get("/api/postcards/inbox")).andExpect(jsonPath("$[0].status", is("DELIVERED")));
        signIn("mei_sea").perform(get("/api/postcards/inbox"))
                .andExpect(jsonPath("$[0].status", is("IN_TRANSIT")))
                .andExpect(jsonPath("$[0].message").doesNotExist())
                .andExpect(jsonPath("$[0].photoUrl").doesNotExist());
    }

    // ---------- 帳號資料 / Account data ----------

    @Test
    void deletingAnAccountRemovesWhatItSent() {
        Delivered card = (Delivered) sendToMei("嗨");
        long theirs = checkIn(mei, hehuan, CheckInMethod.GPS, CHECK_IN);
        String me = users.findById(ME).orElseThrow().getUsername();
        Delivered reply = (Delivered) service.send(mei, reply(theirs, me, card.id()), photo(), SENT);
        Path file = PHOTO_DIR.resolve(postcards.findById(card.id()).orElseThrow().photoFile);
        assertTrue(Files.exists(file));
        Map<String, byte[]> export = accountData.export(mei);
        assertTrue(export.containsKey("photos/" + card.id() + ".jpg"));

        accountData.onAccountDeleted(ME);
        assertFalse(Files.exists(file));
        assertFalse(postcards.existsById(card.id()));
        assertNull(postcards.findById(reply.id()).orElseThrow().replyToId);
    }

    @Test
    void downloadMyDataIncludesPostcards() throws Exception {
        Delivered card = (Delivered) sendToMei("嗨");
        TestApi api = new TestApi(anonymous, outbox);
        String token = api.login("mei_sea@example.com", "hiking2026", "test");
        byte[] zip = anonymous.perform(get("/api/me/export").header("Authorization", TestApi.bearer(token))
                        .header("X-Reauth-Token", api.reauth(token, "hiking2026")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        List<String> names = new java.util.ArrayList<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry e = in.getNextEntry(); e != null; e = in.getNextEntry()) {
                names.add(e.getName());
            }
        }
        assertTrue(names.containsAll(List.of("postcards/received.json", "postcards/sent.json",
                "postcards/photos/" + card.id() + ".jpg")), names.toString());
    }

    // ---------- 小工具 / Helpers ----------

    private void weather(boolean demo) {
        doAnswer(call -> {
            LocalDateTime now = call.getArgument(2);
            LocalDateTime hour = now.truncatedTo(ChronoUnit.HOURS);
            return new WeatherForecast("", "", "", now, demo, 1, null, List.of(
                    new HourForecast(hour.minusHours(1), 1, "多雲", 0, 1), new HourForecast(hour, 3, "晴", 0, 3),
                    new HourForecast(hour.plusHours(1), 5, "多雲", 0, 5)));
        }).when(weather).forecast(any(), any(), any());
    }

    private Place place(String name) {
        return places.findAll().stream().filter(p -> p.getName().equals(name)).findFirst().orElseThrow();
    }

    private long checkIn(long userId, Place place, CheckInMethod method, LocalDateTime at) {
        return checkIns.save(new CheckIn(userId, place, method, method != CheckInMethod.MANUAL, place.getLatitude(),
                place.getLongitude(), 10.0, 5, 1, at, at)).getId();
    }

    private PostcardView sendToMei(String message) {
        return service.send(ME, friend(checkIn(ME, hehuan, CheckInMethod.GPS, CHECK_IN), "mei_sea", message), photo(), SENT);
    }

    private static PostcardRequest friend(long checkIn, String username, String message) {
        return new PostcardRequest(checkIn, DeliveryType.FRIEND, username, null, message, true, CHECK_IN, 24.14, 121.27, null);
    }

    private static PostcardRequest reply(long checkIn, String username, Long to) {
        return new PostcardRequest(checkIn, DeliveryType.FRIEND, username, to, "回信", true, CHECK_IN, 24.14, 121.27, null);
    }

    private static PostcardRequest self(long checkIn, DeliverAfter after, String message) {
        return new PostcardRequest(checkIn, DeliveryType.SELF, null, null, message, true, CHECK_IN, 24.14, 121.27, after);
    }

    private static PostcardRequest request(long checkIn, LocalDateTime takenAt, Double lat, Double lng) {
        return new PostcardRequest(checkIn, DeliveryType.FRIEND, "mei_sea", null, "嗨", true, takenAt, lat, lng, null);
    }

    private void assertRefused(String code, PostcardRequest request, LocalDateTime now) {
        assertEquals(code, assertThrows(ApiException.class, () -> service.send(ME, request, photo(), now)).getCode());
    }

    private void refused(String json, String code) throws Exception {
        send(asMe, json).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code", is(code)));
    }

    private static String data(long checkIn, String type, String recipient, Integer replyTo, LocalDateTime takenAt) {
        // 多送的郵戳欄位要被忽略 / Extra postmark fields must be ignored
        return """
                {"checkInId": %d, "deliveryType": "%s", "recipientUsername": %s, "replyToId": %s, "message": "雲海在腳下",
                 "handwriting": true, "photoTakenAt": "%s", "photoLatitude": 24.14, "photoLongitude": 121.27,
                 "postmarkPlace": "聖母峰"}""".formatted(checkIn, type, recipient, replyTo, takenAt);
    }

    private static MockMultipartFile json(String body) {
        return new MockMultipartFile("data", "", "application/json", body.getBytes(StandardCharsets.UTF_8));
    }

    private static MockMultipartFile photo() {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(40, 30, BufferedImage.TYPE_INT_ARGB), "png", out);
            return new MockMultipartFile("photo", "a.png", "image/png", out.toByteArray());
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ResultActions send(MockMvc mvc, String json) throws Exception {
        return mvc.perform(multipart("/api/postcards").file(json(json)).file(photo()));
    }

    private MockMvc signIn(String username) throws Exception {
        String token = new TestApi(anonymous, outbox).login(username + "@example.com", "hiking2026", "test");
        return MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBeansOfType(Filter.class).values().toArray(new Filter[0]))
                .defaultRequest(get("/").header("Authorization", "Bearer " + token)).build();
    }

    private static long photoCount() throws Exception {
        if (!Files.isDirectory(PHOTO_DIR)) {
            return 0;
        }
        try (Stream<Path> files = Files.list(PHOTO_DIR)) {
            return files.count();
        }
    }
}
