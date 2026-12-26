package com.sportmap.admin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import com.sportmap.place.Place;
import com.sportmap.place.PlaceStatus;
import com.sportmap.place.SportType;

/**
 * 管理後台：地點管理（工作包 K，功能 #28）。瀏覽器打開 http://localhost:8080/admin/places
 * Admin back office: place management (package K, feature #28). Open http://localhost:8080/admin/places
 *
 * GET  /admin/places?q=&sport=&status=  列表＋搜尋＋篩選 / list, search and filter
 * GET  /admin/places/new                新增表單 / add form
 * POST /admin/places                    新增 / create
 * GET  /admin/places/{id}/edit          編輯表單 / edit form
 * POST /admin/places/{id}               儲存編輯 / save an edit
 * POST /admin/places/{id}/status        上架、下架、審核通過 / list, take down, approve
 *
 * 下架的地點不會出現在 App 的地圖和搜尋（PlaceRepository.search 只回上架中的），但舊行程仍查得到。
 * 沒有刪除：已有行程、打卡會指向地點，所以只做下架。
 * 這裡只負責接收表單和顯示頁面，規則與存檔都在 AdminPlaceService（系統分析的 P1 → P2 → P4）。
 * This class only receives forms and shows pages; rules and saving live in AdminPlaceService (P1 → P2 → P4).
 *
 * Hidden places disappear from the app's map and search (PlaceRepository.search returns listed ones only), but old
 * trips can still look them up. There is no delete: trips and check-ins point at places, so places are only hidden.
 */
@Controller
public class AdminPlaceController {

    private final AdminPlaceService service;

    public AdminPlaceController(AdminPlaceService service) {
        this.service = service;
    }

    @GetMapping("/admin/places")
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) String sport,
                       @RequestParam(required = false) String status,
                       Model model) {
        SportType sportFilter = parse(SportType.class, sport);
        PlaceStatus statusFilter = parse(PlaceStatus.class, status);
        String query = q == null || q.isBlank() ? null : q.trim();
        model.addAttribute("places", service.search(sportFilter, statusFilter, query));
        model.addAttribute("total", service.count());
        model.addAttribute("checkinCounts", service.checkinCounts());
        model.addAttribute("q", query == null ? "" : query);
        model.addAttribute("sport", sportFilter == null ? "" : sportFilter.name());
        model.addAttribute("status", statusFilter == null ? "" : statusFilter.name());
        addLabels(model);
        return "admin/places";
    }

    @GetMapping("/admin/places/new")
    public String newForm(Model model) {
        return form(model, new PlaceForm(), null, Map.of());
    }

    @PostMapping("/admin/places")
    public String create(@ModelAttribute PlaceForm form, Model model, RedirectAttributes redirect) {
        AdminPlaceService.SaveResult result = service.create(form);
        if (!result.ok()) {
            return form(model, form, null, result.errors());
        }
        redirect.addFlashAttribute("message", "已新增「" + result.place().getName() + "」");
        return "redirect:/admin/places";
    }

    @GetMapping("/admin/places/{id}/edit")
    public String editForm(@PathVariable long id, Model model) {
        Place place = find(id);
        return form(model, PlaceForm.of(place), place, Map.of());
    }

    @PostMapping("/admin/places/{id}")
    public String update(@PathVariable long id, @ModelAttribute PlaceForm form, Model model,
                         RedirectAttributes redirect) {
        Place place = find(id);
        AdminPlaceService.SaveResult result = service.update(place, form);
        if (!result.ok()) {
            return form(model, form, place, result.errors());
        }
        redirect.addFlashAttribute("message", "已儲存「" + place.getName() + "」");
        return "redirect:/admin/places";
    }

    @PostMapping("/admin/places/{id}/status")
    public String changeStatus(@PathVariable long id, @RequestParam String to,
                               @RequestParam(required = false) String q,
                               @RequestParam(required = false) String sport,
                               @RequestParam(required = false) String status,
                               RedirectAttributes redirect) {
        Place place = find(id);
        PlaceStatus target = parse(PlaceStatus.class, to);
        if (target == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "未知的狀態 / Unknown status");
        }
        AdminPlaceService.StatusChange change = service.changeStatus(place, target);
        if (change.action() != null) {
            redirect.addFlashAttribute("message", "「" + place.getName() + "」已" + change.action());
        }
        // 回到原本的搜尋條件 / Return to the same search
        UriComponentsBuilder back = UriComponentsBuilder.fromPath("/admin/places");
        if (q != null && !q.isBlank()) back.queryParam("q", q);
        if (sport != null && !sport.isBlank()) back.queryParam("sport", sport);
        if (status != null && !status.isBlank()) back.queryParam("status", status);
        return "redirect:" + back.encode().build().toUriString();
    }

    private String form(Model model, PlaceForm form, Place place, Map<String, String> errors) {
        model.addAttribute("form", form);
        model.addAttribute("place", place);
        model.addAttribute("errors", errors);
        // 縣市選單：本島 19 縣市，再加上這個地點原本的縣市（如果不在清單裡）
        // County options: the 19 main-island counties, plus the place's own county if it is not one of them
        List<String> counties = new ArrayList<>(AdminLabels.COUNTIES);
        if (!form.getCounty().isBlank() && !counties.contains(form.getCounty())) counties.add(form.getCounty());
        model.addAttribute("counties", counties);
        model.addAttribute("difficulties", AdminLabels.DIFFICULTIES);
        addLabels(model);
        return "admin/place-form";
    }

    private void addLabels(Model model) {
        model.addAttribute("sportLabels", AdminLabels.SPORT);
        model.addAttribute("sportColors", AdminLabels.SPORT_COLOR);
        model.addAttribute("statusLabels", AdminLabels.STATUS);
        model.addAttribute("sourceLabels", AdminLabels.SOURCE);
    }

    // 找不到就回 404 / 404 when not found
    private Place find(long id) {
        return service.find(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到這個地點 / Place not found"));
    }

    // 空白或不認得的值當成不篩選 / Blank or unknown values mean no filter
    private static <E extends Enum<E>> E parse(Class<E> type, String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Enum.valueOf(type, value.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
