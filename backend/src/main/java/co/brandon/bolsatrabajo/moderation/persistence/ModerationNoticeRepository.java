package co.brandon.bolsatrabajo.moderation.persistence;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import co.brandon.bolsatrabajo.moderation.domain.ModerationNotice;
public interface ModerationNoticeRepository extends JpaRepository<ModerationNotice, Long> {
    Page<ModerationNotice> findAllByRecipient_Id(Long id, Pageable pageable);

    /** Un aviso solo es visible para su destinatario: buscar por id y destinatario evita revelar avisos ajenos. */
    Optional<ModerationNotice> findByIdAndRecipient_Id(Long id, Long recipientId);

    long countByRecipient_IdAndReadAtIsNull(Long recipientId);

    /** Marca como leídos, en una sola sentencia, los avisos sin leer de la persona; devuelve cuántos cambió. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update ModerationNotice n set n.readAt = :now where n.recipient.id = :recipientId and n.readAt is null")
    int markAllRead(@Param("recipientId") Long recipientId, @Param("now") Instant now);
}
