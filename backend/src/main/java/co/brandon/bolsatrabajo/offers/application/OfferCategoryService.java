package co.brandon.bolsatrabajo.offers.application;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.brandon.bolsatrabajo.offers.dto.CategoryResponse;
import co.brandon.bolsatrabajo.offers.persistence.OfferCategoryRepository;

@Service
public class OfferCategoryService {
    private final OfferCategoryRepository categories;

    public OfferCategoryService(OfferCategoryRepository categories) {
        this.categories = categories;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> activeCategories() {
        return categories.findAllByActiveTrueOrderByNameAsc().stream()
                .map(category -> new CategoryResponse(category.getId(), category.getName())).toList();
    }
}
