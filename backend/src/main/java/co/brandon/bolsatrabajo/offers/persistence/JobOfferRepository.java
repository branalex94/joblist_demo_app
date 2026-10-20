package co.brandon.bolsatrabajo.offers.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import co.brandon.bolsatrabajo.offers.domain.OfferType;

public interface JobOfferRepository extends JpaRepository<JobOffer, Long> {
    Optional<JobOffer> findByIdAndAuthor_Id(Long id, Long authorId);
    List<JobOffer> findAllByAuthor_IdOrderByCreatedAtDesc(Long authorId);
    List<JobOffer> findAllByStatusOrderByCreatedAtAsc(co.brandon.bolsatrabajo.offers.domain.OfferStatus status);

    @Query("select o from JobOffer o where o.status = co.brandon.bolsatrabajo.offers.domain.OfferStatus.ACTIVE "
            + "and (:text is null or lower(o.title) like lower(concat('%', :text, '%')) "
            + "or lower(o.description) like lower(concat('%', :text, '%')) "
            + "or lower(o.responsibilities) like lower(concat('%', :text, '%'))) "
            + "and (:categoryId is null or o.category.id = :categoryId) "
            + "and (:type is null or o.type = :type) "
            + "and (:municipality is null or lower(o.municipality) like lower(concat('%', :municipality, '%'))) "
            + "order by o.createdAt desc")
    Page<JobOffer> searchPublic(@Param("text") String text, @Param("categoryId") Long categoryId,
            @Param("type") OfferType type, @Param("municipality") String municipality, Pageable pageable);

    Optional<JobOffer> findByIdAndStatus(Long id, co.brandon.bolsatrabajo.offers.domain.OfferStatus status);
}
