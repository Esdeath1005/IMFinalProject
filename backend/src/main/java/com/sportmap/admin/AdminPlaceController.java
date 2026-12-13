package com.sportmap.admin;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import com.sportmap.common.CurrentUser;
import com.sportmap.place.Place;
import com.sportmap.place.PlaceRepository;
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
 * Hidden places disappear from the app's map and search (PlaceRepository.search returns listed ones only), but old
 * trips can still look them up. There is no delete: trips and check-ins point at places, so places are only hidden.
 */
@Controller
public class AdminPlaceController {

    private final PlaceRepository places;
    private final AdminActionRepository actions;

    public AdminPlaceController(PlaceRepository places, AdminActionRepository actions) {
        this.places = places;
        this.actions = actions;
    }

    @GetMapping("/admin/places")
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) String sport,
                       @RequestParam(required = false) String status,
                       Model model) {
        SportType sportFilter = parse(SportType.class, sport);
        PlaceStatus statusFilter = parse(PlaceStatus.class, status);
        String query = q == null || q.isBlank() ? null : q.trim();
        List<Place> found = places.adminSearch(sportFilter, statusFilter, query);
        model.addAttribute("places", found);
        model.addAttribute("total", places.count());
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
    @Transactional
    public String create(@ModelAttribute PlaceForm form, Model model, RedirectAttributes redirect) {
        Map<String, String> errors = new java.util.LinkedHashMap<>(form.validate());
        if (!errors.containsKey("name") && !places.findByName(form.getName()).isEmpty()) {
            // 名稱要唯一：PlaceSeeder 用名稱比對，同名會被當成同一個地點 / Names must be unique: PlaceSeeder matches by name
            errors.put("name", "已經有同名的地點");
        }
        if (!errors.isEmpty()) {
            return form(model, form, null, errors);
        }
        Place saved = places.save(form.newPlace());
        log("新增地點", saved);
        redirect.addFlashAttribute("message", "已新增「" + saved.getName() + "」");
        return "redirect:/admin/places";
    }

    @GetMapping("/admin/places/{id}/edit")
    public String editForm(@PathVariable long id, Model model) {
        Place place = find(id);
        return form(model, PlaceForm.of(place), place, Map.of());
    }

    @PostMapping("/admin/places/{id}")
    @Transactional
    public String update(@PathVariable long id, @ModelAttribute PlaceForm form, Model model,
                         RedirectAttributes redirect) {
        Place place = find(id);
        // 名稱不能改：PlaceSeeder 每次啟動用名稱比對，改名後會再新增一個舊名的地點
        // The name cannot change: PlaceSeeder matches by name on every start and would re-add the old name
        form.setName(place.getName());
        Map<String, String> errors = form.validate();
        if (!errors.isEmpty()) {
            return form(model, form, place, errors);
        }
        form.applyTo(place);
        places.save(place);
        log("編輯地點", place);
        redirect.addFlashAttribute("message", "已儲存「" + place.getName() + "」");
        return "redirect:/admin/places";
    }

    @PostMapping("/admin/places/{id}/status")
    @Transactional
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
        PlaceStatus before = place.getStatus();
        if (before != target) {
            place.setStatus(target);
            places.save(place);
            String action = target == PlaceStatus.HIDDEN ? "下架"
                    : before == PlaceStatus.PENDING ? "審核通過並上架"
                    : target == PlaceStatus.LISTED ? "重新上架" : "改為待審核";
            log(action, place);
            redirect.addFlashAttribute("message", "「" + place.getName() + "」已" + action);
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

    private Place find(long id) {
        return places.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到這個地點 / Place not found"));
    }

    private void log(String action, Place place) {
        actions.save(new AdminAction(CurrentUser.id(), action, "PLACE", place.getId(), place.getName(),
                LocalDateTime.now()));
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
