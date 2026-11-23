package co.brandon.bolsatrabajo.moderation.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import co.brandon.bolsatrabajo.moderation.domain.ModerationReport;
import co.brandon.bolsatrabajo.moderation.domain.ReportStatus;
import co.brandon.bolsatrabajo.moderation.domain.ReportTargetType;

public interface ModerationReportRepository extends JpaRepository<ModerationReport, Long> {
    boolean existsByCurrentDeduplicationKey(String key);
    long countByTargetTypeAndTargetIdAndStatus(ReportTargetType targetType, Long targetId, ReportStatus status);
    Page<ModerationReport> findAllByStatus(ReportStatus status, Pageable pageable);

    /** Los reportes de un objetivo en un estado, del más antiguo al más reciente; la cascada de una decisión sobre una oferta. */
    java.util.List<ModerationReport> findAllByTargetTypeAndTargetIdAndStatusOrderByIdAsc(ReportTargetType targetType,
            Long targetId, ReportStatus status);

    /**
     * Cola de revisión: un objetivo por fila con sus reportes abiertos, del que lleva más tiempo esperando al más
     * reciente. Agrupa y pagina en la base de datos; el orden es fijo, por eso no se le pasa un {@code Sort}.
     */
    @Query(value = "select target_type as targetType, target_id as targetId, count(*) as reportCount "
            + "from moderation_reports where status = 'OPEN' group by target_type, target_id "
            + "order by min(created_at), target_type, target_id",
            countQuery = "select count(*) from (select 1 from moderation_reports where status = 'OPEN' "
                    + "group by target_type, target_id) queue",
            nativeQuery = true)
    Page<ReportQueueRow> openQueue(Pageable pageable);
    @Query("select count(distinct report.reporter.id) from ModerationReport report where report.targetType = :type and report.targetId = :targetId and report.createdAt > :after and report.status <> co.brandon.bolsatrabajo.moderation.domain.ReportStatus.DISMISSED")
    long countDistinctValidReportersSince(@Param("type") ReportTargetType type,@Param("targetId") Long targetId,@Param("after") java.time.Instant after);
}
