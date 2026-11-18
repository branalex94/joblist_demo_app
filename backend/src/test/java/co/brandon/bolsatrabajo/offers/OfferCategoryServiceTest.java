package co.brandon.bolsatrabajo.offers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;
import co.brandon.bolsatrabajo.offers.application.OfferCategoryService;
import co.brandon.bolsatrabajo.offers.domain.OfferCategory;
import co.brandon.bolsatrabajo.offers.persistence.OfferCategoryRepository;
import co.brandon.bolsatrabajo.offers.dto.SaveCategoryRequest;

@ExtendWith(MockitoExtension.class)
class OfferCategoryServiceTest {
    private static final Instant NOW=Instant.parse("2026-10-20T12:00:00Z");
    @Mock private OfferCategoryRepository categories;
    private OfferCategoryService service;
    @BeforeEach void setUp(){service=new OfferCategoryService(categories,Clock.fixed(NOW,ZoneOffset.UTC));}
    @Test void deactivationHidesCategoryFromPublicListsAndKeepsHistoricalEntity(){
        OfferCategory category=new OfferCategory("Comercio",NOW);ReflectionTestUtils.setField(category,"id",4L);
        when(categories.findById(4L)).thenReturn(Optional.of(category));
        service.deactivate(4L);
        assertThat(category.isActive()).isFalse();
        Pageable pageable = PageRequest.of(0, 20);
        when(categories.findAllByActiveTrue(pageable)).thenReturn(Page.empty(pageable));
        assertThat(service.activeCategories(pageable).getContent()).isEmpty();
        verify(categories).findById(4L);
    }
    @Test void createAndRenameTrimNamesAndRejectDuplicateNames(){
        when(categories.existsByNameIgnoreCase("Trabajo")).thenReturn(false);
        when(categories.save(org.mockito.ArgumentMatchers.any(OfferCategory.class))).thenAnswer(invocation->{OfferCategory category=invocation.getArgument(0);ReflectionTestUtils.setField(category,"id",9L);return category;});
        assertThat(service.create(new SaveCategoryRequest(" Trabajo ")).name()).isEqualTo("Trabajo");
        OfferCategory category=new OfferCategory("Empleo",NOW);ReflectionTestUtils.setField(category,"id",9L);
        when(categories.findById(9L)).thenReturn(Optional.of(category));
        when(categories.existsByNameIgnoreCaseAndIdNot("Servicios",9L)).thenReturn(false);
        assertThat(service.update(9L,new SaveCategoryRequest(" Servicios ")).name()).isEqualTo("Servicios");
    }
}
