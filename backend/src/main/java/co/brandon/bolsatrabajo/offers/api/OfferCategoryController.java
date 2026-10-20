package co.brandon.bolsatrabajo.offers.api;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.offers.application.OfferCategoryService;
import co.brandon.bolsatrabajo.offers.dto.CategoryResponse;

@RestController
@RequestMapping("/api/categories")
public class OfferCategoryController {
    private final OfferCategoryService categories;

    public OfferCategoryController(OfferCategoryService categories) {
        this.categories = categories;
    }

    @GetMapping
    public List<CategoryResponse> activeCategories() {
        return categories.activeCategories();
    }
}
