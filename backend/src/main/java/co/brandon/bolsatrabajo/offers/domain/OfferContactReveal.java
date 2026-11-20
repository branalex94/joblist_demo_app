package co.brandon.bolsatrabajo.offers.domain;

import java.time.Instant;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Una consulta de contacto entregada: qué cuenta obtuvo el teléfono del autor de qué oferta de servicio y cuándo. */
@Entity
@Table(name = "offer_contact_reveals", indexes = @Index(
        name = "idx_offer_contact_reveals_viewer_revealed_at", columnList = "viewer_id, revealed_at"))
public class OfferContactReveal {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offer_id", nullable = false)
    private JobOffer offer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "viewer_id", nullable = false)
    private UserAccount viewer;

    @Column(name = "revealed_at", nullable = false, updatable = false)
    private Instant revealedAt;

    protected OfferContactReveal() {}

    public OfferContactReveal(JobOffer offer, UserAccount viewer, Instant revealedAt) {
        this.offer = offer;
        this.viewer = viewer;
        this.revealedAt = revealedAt;
    }

    public Long getId() { return id; }
    public JobOffer getOffer() { return offer; }
    public UserAccount getViewer() { return viewer; }
    public Instant getRevealedAt() { return revealedAt; }
}
