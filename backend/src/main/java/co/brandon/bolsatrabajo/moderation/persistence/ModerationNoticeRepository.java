package co.brandon.bolsatrabajo.moderation.persistence;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import co.brandon.bolsatrabajo.moderation.domain.ModerationNotice;
public interface ModerationNoticeRepository extends JpaRepository<ModerationNotice, Long> { List<ModerationNotice> findAllByRecipient_IdOrderByCreatedAtDesc(Long id); }
