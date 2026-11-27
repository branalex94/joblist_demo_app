package co.brandon.bolsatrabajo.moderation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import co.brandon.bolsatrabajo.ApiContractIntegrationTest;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationActionRepository;

/**
 * Los conteos del historial contra PostgreSQL real: cuántas advertencias tiene una cuenta, solo con las acciones
 * `WARN` sobre `USER` de esa cuenta. Todos los parámetros llevan siempre valor (tipo, acción e identificadores).
 */
class ModerationActionRepositoryIntegrationTest extends ApiContractIntegrationTest {
    @Autowired private ModerationActionRepository actions;

    private void action(String targetType, String targetId, String action) {
        jdbc.update("""
                insert into moderation_actions (actor_id, target_type, target_id, action, reason, created_at)
                values ('1', ?, ?, ?, 'Motivo', now())""", targetType, targetId, action);
    }

    private String idOf(String phone) {
        return String.valueOf(jdbc.queryForObject("select id from user_accounts where phone = ?", Long.class, phone));
    }

    private Map<String, Long> counts(List<String> ids) {
        return actions.countByTargetIds("USER", "WARN", ids).stream()
                .collect(Collectors.toMap(row -> row.getTargetId(), row -> row.getTotal()));
    }

    @Test
    void anAccountWithoutWarningsCountsZero() throws Exception {
        String account = idOf(verifiedAccount());

        assertThat(actions.countByTargetTypeAndTargetIdAndAction("USER", account, "WARN")).isZero();
    }

    @Test
    void anAccountCountsOnlyItsOwnWarnings() throws Exception {
        String account = idOf(verifiedAccount());
        String other = idOf(verifiedAccount());
        action("USER", account, "WARN");
        action("USER", account, "WARN");
        action("USER", account, "WARN");
        action("USER", other, "WARN");

        assertThat(actions.countByTargetTypeAndTargetIdAndAction("USER", account, "WARN")).isEqualTo(3);
        assertThat(actions.countByTargetTypeAndTargetIdAndAction("USER", other, "WARN")).isEqualTo(1);
    }

    @Test
    void otherActionsOnTheSameAccountDoNotCount() throws Exception {
        String account = idOf(verifiedAccount());
        action("USER", account, "WARN");
        action("USER", account, "SUSPENDED");
        action("USER", account, "RESTORED");

        assertThat(actions.countByTargetTypeAndTargetIdAndAction("USER", account, "WARN")).isEqualTo(1);
    }

    @Test
    void anActionOnAnOfferWithTheSameIdentifierDoesNotCount() throws Exception {
        String account = idOf(verifiedAccount());
        action("OFFER", account, "WARN");
        action("USER", account, "WARN");

        assertThat(actions.countByTargetTypeAndTargetIdAndAction("USER", account, "WARN")).isEqualTo(1);
        assertThat(counts(List.of(account))).containsEntry(account, 1L);
    }

    @Test
    void theGroupedQueryReturnsOnlyTheRequestedAccountsThatHaveWarnings() throws Exception {
        String warned = idOf(verifiedAccount());
        String twice = idOf(verifiedAccount());
        String clean = idOf(verifiedAccount());
        String notRequested = idOf(verifiedAccount());
        action("USER", warned, "WARN");
        action("USER", twice, "WARN");
        action("USER", twice, "WARN");
        action("USER", clean, "SUSPENDED");
        action("USER", notRequested, "WARN");

        assertThat(counts(List.of(warned, twice, clean))).containsExactlyInAnyOrderEntriesOf(Map.of(warned, 1L, twice, 2L));
    }

    @Test
    void theGroupedQueryAnswersAPageOfAccountsAtOnce() throws Exception {
        List<String> page = List.of(idOf(verifiedAccount()), idOf(verifiedAccount()), idOf(verifiedAccount()));
        action("USER", page.get(0), "WARN");
        action("USER", page.get(2), "WARN");
        action("USER", page.get(2), "WARN");

        assertThat(counts(page)).containsExactlyInAnyOrderEntriesOf(Map.of(page.get(0), 1L, page.get(2), 2L));
    }
}
