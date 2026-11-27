package co.brandon.bolsatrabajo.moderation.persistence;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import co.brandon.bolsatrabajo.moderation.domain.ModerationAction;
public interface ModerationActionRepository extends JpaRepository<ModerationAction, Long> {
    java.util.Optional<ModerationAction> findFirstByTargetTypeAndTargetIdAndActionAndSuspensionUntilIsNotNullOrderByCreatedAtDesc(String targetType,String targetId,String action);

    /** Cuántas veces se aplicó una acción sobre un objetivo; los tres parámetros siempre llevan valor. */
    long countByTargetTypeAndTargetIdAndAction(String targetType, String targetId, String action);

    /**
     * Cuántas veces se aplicó una acción sobre cada uno de los objetivos pedidos, en una sola consulta; un objetivo sin
     * acciones no aparece. Los identificadores son texto (como en el historial) y la lista nunca debe estar vacía.
     */
    @Query("select a.targetId as targetId, count(a) as total from ModerationAction a "
            + "where a.targetType = :targetType and a.action = :action and a.targetId in :targetIds group by a.targetId")
    List<ActionCount> countByTargetIds(@Param("targetType") String targetType, @Param("action") String action,
            @Param("targetIds") Collection<String> targetIds);

    /** Una fila del conteo agrupado: el objetivo y cuántas acciones tiene. */
    interface ActionCount {
        String getTargetId();
        long getTotal();
    }
}
