package co.brandon.bolsatrabajo.moderation.persistence;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import co.brandon.bolsatrabajo.moderation.domain.ModerationAppeal;
public interface ModerationAppealRepository extends JpaRepository<ModerationAppeal, Long> { List<ModerationAppeal> findAllByStatusOrderByCreatedAtAsc(String status); boolean existsByAppellant_IdAndTargetTypeAndTargetIdAndStatus(Long appellantId, String targetType, String targetId, String status); }
