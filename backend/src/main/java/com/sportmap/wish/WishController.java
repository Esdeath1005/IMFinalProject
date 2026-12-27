package com.sportmap.wish;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.sportmap.common.CurrentUser;
import com.sportmap.wish.WishDtos.CreateRequest;
import com.sportmap.wish.WishDtos.UpdateRequest;
import com.sportmap.wish.WishDtos.WishView;
import com.sportmap.wish.WishDtos.YearView;

import jakarta.validation.Valid;

/**
 * 願望清單 API（第 3 份）。都要登入，只看得到自己的。
 * Wish list API (share 3). Sign-in required; users only see their own wishes.
 *
 * GET    /api/wishes?year=2026  這一年的願望和達成率（沒給 year 就是今年）/ the year's wishes and rate (default: this year)
 * POST   /api/wishes            新增；同一年已有這個地點回 409 / add; 409 when that year already has the place
 * PUT    /api/wishes/{id}       改年、月、備註，例如移到明年 / change year, month and note, e.g. move to next year
 * DELETE /api/wishes/{id}       移除 / remove
 *
 * 錯誤格式 / Errors: {"code","message","details"}（common/ApiErrorHandler）
 */
@RestController
@RequestMapping("/api/wishes")
public class WishController {

    private final WishService wishService;

    public WishController(WishService wishService) {
        this.wishService = wishService;
    }

    @GetMapping
    public YearView year(@RequestParam(required = false) Integer year) {
        return wishService.year(CurrentUser.id(), year);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WishView create(@Valid @RequestBody CreateRequest request) {
        return wishService.create(CurrentUser.id(), request);
    }

    @PutMapping("/{id}")
    public WishView update(@PathVariable long id, @Valid @RequestBody UpdateRequest request) {
        return wishService.update(CurrentUser.id(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        wishService.delete(CurrentUser.id(), id);
    }
}
