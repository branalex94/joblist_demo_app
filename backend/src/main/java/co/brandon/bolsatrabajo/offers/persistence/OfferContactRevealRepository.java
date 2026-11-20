package co.brandon.bolsatrabajo.offers.persistence;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import co.brandon.bolsatrabajo.offers.domain.OfferContactReveal;

public interface OfferContactRevealRepository extends JpaRepository<OfferContactReveal, Long> {
    /** Ofertas distintas cuyo contacto obtuvo la cuenta desde el instante dado; las repeticiones cuentan una vez. */
    @Query("select count(distinct r.offer.id) from OfferContactReveal r "
            + "where r.viewer.id = :viewerId and r.revealedAt > :since")
    long countDistinctOffersRevealedSince(@Param("viewerId") Long viewerId, @Param("since") Instant since);

    boolean existsByViewer_IdAndOffer_IdAndRevealedAtAfter(Long viewerId, Long offerId, Instant since);
}
