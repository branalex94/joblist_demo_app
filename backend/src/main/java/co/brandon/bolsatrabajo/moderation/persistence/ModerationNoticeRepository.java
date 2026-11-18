package co.brandon.bolsatrabajo.moderation.persistence;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import co.brandon.bolsatrabajo.moderation.domain.ModerationNotice;
public interface ModerationNoticeRepository extends JpaRepository<ModerationNotice, Long> { Page<ModerationNotice> findAllByRecipient_Id(Long id, Pageable pageable); }
