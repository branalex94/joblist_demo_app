package co.brandon.bolsatrabajo.offers.application;

import java.util.List;
import java.time.Clock;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import co.brandon.bolsatrabajo.offers.domain.OfferCategory;
import co.brandon.bolsatrabajo.offers.dto.SaveCategoryRequest;
import co.brandon.bolsatrabajo.offers.dto.AdminCategoryResponse;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.brandon.bolsatrabajo.offers.dto.CategoryResponse;
import co.brandon.bolsatrabajo.offers.persistence.OfferCategoryRepository;

@Service
public class OfferCategoryService {
    private final OfferCategoryRepository categories;
    private final Clock clock;

    public OfferCategoryService(OfferCategoryRepository categories, Clock clock) {
        this.categories = categories;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> activeCategories() {
        return categories.findAllByActiveTrueOrderByNameAsc().stream()
                .map(category -> new CategoryResponse(category.getId(), category.getName())).toList();
    }

    @Transactional(readOnly = true)
    public List<AdminCategoryResponse> allCategories() { return categories.findAllByOrderByNameAsc().stream().map(c -> new AdminCategoryResponse(c.getId(),c.getName(),c.isActive())).toList(); }

    @Transactional
    public AdminCategoryResponse create(SaveCategoryRequest request) {
        String name=request.name().trim();
        if(categories.existsByNameIgnoreCase(name)) throw new ResponseStatusException(HttpStatus.CONFLICT,"Category already exists");
        OfferCategory saved=categories.save(new OfferCategory(name,clock.instant())); return response(saved);
    }

    @Transactional
    public AdminCategoryResponse update(long id,SaveCategoryRequest request) {
        OfferCategory category=categories.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Category not found"));
        String name=request.name().trim();
        if(categories.existsByNameIgnoreCaseAndIdNot(name,id)) throw new ResponseStatusException(HttpStatus.CONFLICT,"Category already exists");
        category.rename(name); return response(category);
    }

    @Transactional
    public void deactivate(long id) {
        OfferCategory category=categories.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Category not found")); category.deactivate();
    }

    private static AdminCategoryResponse response(OfferCategory c){return new AdminCategoryResponse(c.getId(),c.getName(),c.isActive());}
}
