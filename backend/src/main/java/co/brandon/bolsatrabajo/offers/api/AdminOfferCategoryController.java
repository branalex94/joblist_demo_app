package co.brandon.bolsatrabajo.offers.api;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import co.brandon.bolsatrabajo.offers.application.OfferCategoryService;
import co.brandon.bolsatrabajo.offers.dto.AdminCategoryResponse;
import co.brandon.bolsatrabajo.offers.dto.SaveCategoryRequest;
import jakarta.validation.Valid;
@RestController
@RequestMapping("/api/admin/categories")
@PreAuthorize("hasRole('ADMIN')")
public class AdminOfferCategoryController {
    private final OfferCategoryService categories;
    public AdminOfferCategoryController(OfferCategoryService categories){this.categories=categories;}
    @GetMapping public List<AdminCategoryResponse> all(){return categories.allCategories();}
    @PostMapping public AdminCategoryResponse create(@Valid @RequestBody SaveCategoryRequest request){return categories.create(request);}
    @PatchMapping("/{id}") public AdminCategoryResponse update(@PathVariable long id,@Valid @RequestBody SaveCategoryRequest request){return categories.update(id,request);}
    @PatchMapping("/{id}/deactivate") public void deactivate(@PathVariable long id){categories.deactivate(id);}
}
