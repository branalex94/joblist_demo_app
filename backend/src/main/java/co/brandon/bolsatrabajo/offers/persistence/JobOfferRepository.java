package co.brandon.bolsatrabajo.offers.persistence;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import co.brandon.bolsatrabajo.offers.domain.OfferType;

public interface JobOfferRepository extends JpaRepository<JobOffer, Long> {
    Optional<JobOffer> findByIdAndAuthor_Id(Long id, Long authorId);
    Page<JobOffer> findAllByAuthor_Id(Long authorId, Pageable pageable);
    /** Autor y categoría llegan cargados: el listado administrativo los lee en cada oferta y evita una consulta por fila. */
    @EntityGraph(attributePaths = {"author", "category"})
    Page<JobOffer> findAllByStatus(co.brandon.bolsatrabajo.offers.domain.OfferStatus status, Pageable pageable);

    @Query("select o from JobOffer o where o.status = co.brandon.bolsatrabajo.offers.domain.OfferStatus.ACTIVE "
            + "and (:text = '' or lower(o.title) like lower(concat('%', :text, '%')) "
            + "or lower(o.description) like lower(concat('%', :text, '%')) "
            + "or lower(o.responsibilities) like lower(concat('%', :text, '%'))) "
            + "and (:categoryId is null or o.category.id = :categoryId) "
            + "and (:type is null or o.type = :type) "
            + "and (:municipality = '' or lower(o.municipality) like lower(concat('%', :municipality, '%'))) "
            + "order by o.createdAt desc")
    Page<JobOffer> searchPublic(@Param("text") String text, @Param("categoryId") Long categoryId,
            @Param("type") OfferType type, @Param("municipality") String municipality, Pageable pageable);

    Optional<JobOffer> findByIdAndStatus(Long id, co.brandon.bolsatrabajo.offers.domain.OfferStatus status);
}
