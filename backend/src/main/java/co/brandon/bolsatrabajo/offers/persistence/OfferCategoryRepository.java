package co.brandon.bolsatrabajo.offers.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import co.brandon.bolsatrabajo.offers.domain.OfferCategory;

public interface OfferCategoryRepository extends JpaRepository<OfferCategory, Long> {
    List<OfferCategory> findAllByActiveTrueOrderByNameAsc();
    Optional<OfferCategory> findByIdAndActiveTrue(Long id);
    List<OfferCategory> findAllByOrderByNameAsc();
    boolean existsByNameIgnoreCase(String name);
    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
