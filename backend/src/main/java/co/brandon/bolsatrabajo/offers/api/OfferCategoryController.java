package co.brandon.bolsatrabajo.offers.api;

import java.util.Set;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.common.web.ApiResponse;
import co.brandon.bolsatrabajo.common.web.PageRequests;
import co.brandon.bolsatrabajo.common.web.PageResponse;
import co.brandon.bolsatrabajo.offers.application.OfferCategoryService;
import co.brandon.bolsatrabajo.offers.dto.CategoryResponse;

@RestController
@RequestMapping("/api/categories")
public class OfferCategoryController {
    static final Set<String> SORTABLE = Set.of("name", "id");

    private final OfferCategoryService categories;

    public OfferCategoryController(OfferCategoryService categories) {
        this.categories = categories;
    }

    @GetMapping
    public ApiResponse<PageResponse<CategoryResponse>> activeCategories(Pageable pageable) {
        return ApiResponse.ok(PageResponse.of(
                categories.activeCategories(PageRequests.resolve(pageable, Sort.by("name"), SORTABLE))));
    }
}
