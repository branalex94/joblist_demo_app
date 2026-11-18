package co.brandon.bolsatrabajo.moderation.persistence;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import co.brandon.bolsatrabajo.moderation.domain.ModerationAppeal;
public interface ModerationAppealRepository extends JpaRepository<ModerationAppeal, Long> { Page<ModerationAppeal> findAllByStatus(String status, Pageable pageable); boolean existsByAppellant_IdAndTargetTypeAndTargetIdAndStatus(Long appellantId, String targetType, String targetId, String status); }
