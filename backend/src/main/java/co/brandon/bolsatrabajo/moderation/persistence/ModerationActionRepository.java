package co.brandon.bolsatrabajo.moderation.persistence;
import org.springframework.data.jpa.repository.JpaRepository;
import co.brandon.bolsatrabajo.moderation.domain.ModerationAction;
public interface ModerationActionRepository extends JpaRepository<ModerationAction, Long> {
    java.util.List<ModerationAction> findAllByOrderByCreatedAtDesc();
    java.util.Optional<ModerationAction> findFirstByTargetTypeAndTargetIdAndActionAndSuspensionUntilIsNotNullOrderByCreatedAtDesc(String targetType,String targetId,String action);
}
