package co.brandon.bolsatrabajo.offers.application;

import java.time.Clock;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;
import co.brandon.bolsatrabajo.offers.domain.OfferCategory;
import co.brandon.bolsatrabajo.offers.dto.SaveCategoryRequest;
import co.brandon.bolsatrabajo.offers.dto.AdminCategoryResponse;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
    public Page<CategoryResponse> activeCategories(Pageable pageable) {
        return categories.findAllByActiveTrue(pageable)
                .map(category -> new CategoryResponse(category.getId(), category.getName()));
    }

    @Transactional(readOnly = true)
    public Page<AdminCategoryResponse> allCategories(Pageable pageable) {
        return categories.findAll(pageable).map(OfferCategoryService::response);
    }

    @Transactional
    public AdminCategoryResponse create(SaveCategoryRequest request) {
        String name=request.name().trim();
        if(categories.existsByNameIgnoreCase(name)) throw new ApiException(ErrorCode.CATEGORY_ALREADY_EXISTS);
        OfferCategory saved=categories.save(new OfferCategory(name,clock.instant())); return response(saved);
    }

    @Transactional
    public AdminCategoryResponse update(long id,SaveCategoryRequest request) {
        OfferCategory category=categories.findById(id).orElseThrow(()->new ApiException(ErrorCode.CATEGORY_NOT_FOUND));
        String name=request.name().trim();
        if(categories.existsByNameIgnoreCaseAndIdNot(name,id)) throw new ApiException(ErrorCode.CATEGORY_ALREADY_EXISTS);
        category.rename(name); return response(category);
    }

    @Transactional
    public AdminCategoryResponse deactivate(long id) {
        OfferCategory category=categories.findById(id).orElseThrow(()->new ApiException(ErrorCode.CATEGORY_NOT_FOUND));
        category.deactivate();
        return response(category);
    }

    private static AdminCategoryResponse response(OfferCategory c){return new AdminCategoryResponse(c.getId(),c.getName(),c.isActive());}
}
