package co.brandon.bolsatrabajo.moderation.persistence;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import co.brandon.bolsatrabajo.moderation.domain.ModerationReport;
import co.brandon.bolsatrabajo.moderation.domain.ReportStatus;
import co.brandon.bolsatrabajo.moderation.domain.ReportTargetType;

public interface ModerationReportRepository extends JpaRepository<ModerationReport, Long> {
    boolean existsByCurrentDeduplicationKey(String key);
    long countByTargetTypeAndTargetIdAndStatus(ReportTargetType targetType, Long targetId, ReportStatus status);
    List<ModerationReport> findAllByStatusOrderByCreatedAtAsc(ReportStatus status);
    @Query("select count(distinct report.reporter.id) from ModerationReport report where report.targetType = :type and report.targetId = :targetId and report.createdAt > :after and report.status <> co.brandon.bolsatrabajo.moderation.domain.ReportStatus.DISMISSED")
    long countDistinctValidReportersSince(@Param("type") ReportTargetType type,@Param("targetId") Long targetId,@Param("after") java.time.Instant after);
}
