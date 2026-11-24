package co.brandon.bolsatrabajo.offers.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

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

    /** Ofertas por lote con su autor cargado, para armar el resumen de varios reportes con una sola consulta. */
    @EntityGraph(attributePaths = {"author"})
    List<JobOffer> findAllByIdIn(Collection<Long> ids);

    /**
     * La oferta con bloqueo de escritura: serializa el envío a revisión por reportes, de modo que dos reportes que
     * cruzan el umbral a la vez lo hagan una sola vez y sin un conflicto de versión.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from JobOffer o where o.id = :id")
    Optional<JobOffer> findByIdForUpdate(@Param("id") Long id);

    /** Las ofertas de una autora de un tipo y estado dados; ambos parámetros siempre llevan valor. */
    List<JobOffer> findAllByAuthor_IdAndTypeAndStatus(Long authorId, OfferType type,
            co.brandon.bolsatrabajo.offers.domain.OfferStatus status);

    Optional<JobOffer> findByIdAndStatus(Long id, co.brandon.bolsatrabajo.offers.domain.OfferStatus status);
}
