package com.sportmap.postcard;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.sportmap.common.CurrentUser;

import jakarta.validation.Valid;

/**
 * 明信片 API，全部要登入 / Postcard API; every endpoint needs a login.
 *
 * POST /api/postcards              寄出：multipart 的 photo（JPG／PNG）＋ data（application/json），成功回 201
 *                                  Send: multipart with photo (JPG/PNG) and data (application/json); 201 on success
 * GET  /api/postcards/inbox        收到的，含運送中的信封 / Received, including envelopes in transit
 * GET  /api/postcards/sent         寄出的 / Sent
 * GET  /api/postcards/{id}         一張；收件人第一次打開會記錄時間 / One; records the recipient's first opening
 * GET  /api/postcards/{id}/photo   照片（JPG），運送中回 403 / The photo (JPG); 403 while in transit
 */
@RestController
@RequestMapping("/api/postcards")
public class PostcardController {

    private static final ZoneId TAIPEI = ZoneId.of("Asia/Taipei");

    private final PostcardService service;

    public PostcardController(PostcardService service) {
        this.service = service;
    }

    // 台灣時間，算到秒 / Taiwan time, to the second
    static LocalDateTime now() {
        return LocalDateTime.now(TAIPEI).truncatedTo(ChronoUnit.SECONDS);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public PostcardView send(@Valid @RequestPart("data") PostcardRequest data,
                             @RequestPart(value = "photo", required = false) MultipartFile photo) {
        return service.send(CurrentUser.id(), data, photo, now());
    }

    @GetMapping("/inbox")
    public List<PostcardView> inbox() {
        return service.inbox(CurrentUser.id(), now());
    }

    @GetMapping("/sent")
    public List<PostcardView> sent() {
        return service.sent(CurrentUser.id(), now());
    }

    @GetMapping("/{id}")
    public PostcardView open(@PathVariable long id) {
        return service.open(CurrentUser.id(), id, now());
    }

    @GetMapping(value = "/{id}/photo", produces = MediaType.IMAGE_JPEG_VALUE)
    public byte[] photo(@PathVariable long id) {
        return service.photo(CurrentUser.id(), id);
    }
}
