package co.brandon.bolsatrabajo.offers.api;

import java.util.Set;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.common.web.ApiResponse;
import co.brandon.bolsatrabajo.common.web.PageRequests;
import co.brandon.bolsatrabajo.common.web.PageResponse;
import co.brandon.bolsatrabajo.offers.application.OfferCategoryService;
import co.brandon.bolsatrabajo.offers.dto.AdminCategoryResponse;
import co.brandon.bolsatrabajo.offers.dto.SaveCategoryRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/categories")
@PreAuthorize("hasRole('ADMIN')")
public class AdminOfferCategoryController {
    static final Set<String> SORTABLE = Set.of("name", "id");

    private final OfferCategoryService categories;

    public AdminOfferCategoryController(OfferCategoryService categories) {
        this.categories = categories;
    }

    @GetMapping
    public ApiResponse<PageResponse<AdminCategoryResponse>> all(Pageable pageable) {
        return ApiResponse.ok(PageResponse.of(
                categories.allCategories(PageRequests.resolve(pageable, Sort.by("name"), SORTABLE))));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AdminCategoryResponse> create(@Valid @RequestBody SaveCategoryRequest request) {
        return ApiResponse.created(categories.create(request));
    }

    @PatchMapping("/{id}")
    public ApiResponse<AdminCategoryResponse> update(@PathVariable long id,
            @Valid @RequestBody SaveCategoryRequest request) {
        return ApiResponse.ok(categories.update(id, request));
    }

    @PatchMapping("/{id}/deactivate")
    public ApiResponse<AdminCategoryResponse> deactivate(@PathVariable long id) {
        return ApiResponse.ok(categories.deactivate(id));
    }
}
