package co.brandon.bolsatrabajo.offers.persistence;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import co.brandon.bolsatrabajo.offers.domain.OfferCategory;

public interface OfferCategoryRepository extends JpaRepository<OfferCategory, Long> {
    Page<OfferCategory> findAllByActiveTrue(Pageable pageable);
    Optional<OfferCategory> findByIdAndActiveTrue(Long id);
    boolean existsByNameIgnoreCase(String name);
    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
