package co.brandon.bolsatrabajo.moderation.persistence;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import co.brandon.bolsatrabajo.moderation.domain.ModerationReport;
import co.brandon.bolsatrabajo.moderation.domain.ReportStatus;
import co.brandon.bolsatrabajo.moderation.domain.ReportTargetType;

public interface ModerationReportRepository extends JpaRepository<ModerationReport, Long> {
    boolean existsByCurrentDeduplicationKey(String key);
    long countByTargetTypeAndTargetIdAndStatus(ReportTargetType targetType, Long targetId, ReportStatus status);
    List<ModerationReport> findAllByStatusOrderByCreatedAtAsc(ReportStatus status);
}
