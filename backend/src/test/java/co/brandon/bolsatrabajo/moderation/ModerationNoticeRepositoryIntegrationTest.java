package co.brandon.bolsatrabajo.moderation;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import co.brandon.bolsatrabajo.ApiContractIntegrationTest;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationNoticeRepository;

/**
 * Las consultas de avisos contra PostgreSQL real: pertenencia por destinatario, conteo de sin leer y marcado
 * masivo. Los parámetros llevan siempre valor (ids e instante), sin opcionales.
 */
class ModerationNoticeRepositoryIntegrationTest extends ApiContractIntegrationTest {
    private static final Instant CREATED = Instant.parse("2026-11-20T10:00:00Z");
    private static final Instant ALREADY_READ = Instant.parse("2026-11-20T11:00:00Z");
    private static final Instant NOW = Instant.parse("2026-11-21T12:00:00Z");

    @Autowired private ModerationNoticeRepository notices;
    @Autowired private PlatformTransactionManager transactions;

    /** El marcado masivo exige una transacción, que en producción abre el servicio. */
    private int markAll(long recipientId, Instant now) {
        return new TransactionTemplate(transactions).execute(status -> notices.markAllRead(recipientId, now));
    }

    @Test
    void withoutNoticesTheCountIsZeroAndNothingChanges() throws Exception {
        long account = accountId(verifiedAccount());

        assertThat(notices.countByRecipient_IdAndReadAtIsNull(account)).isZero();
        assertThat(markAll(account, NOW)).isZero();
    }

    @Test
    void theCountIgnoresReadNoticesAndThoseOfOtherAccounts() throws Exception {
        long account = accountId(verifiedAccount());
        long other = accountId(verifiedAccount());
        notice(account, null);
        notice(account, null);
        notice(account, ALREADY_READ);
        notice(other, null);

        assertThat(notices.countByRecipient_IdAndReadAtIsNull(account)).isEqualTo(2);
        assertThat(notices.countByRecipient_IdAndReadAtIsNull(other)).isEqualTo(1);
    }

    @Test
    void aNoticeIsOnlyFoundByItsRecipient() throws Exception {
        long account = accountId(verifiedAccount());
        long other = accountId(verifiedAccount());
        long notice = notice(account, null);

        assertThat(notices.findByIdAndRecipient_Id(notice, account)).isPresent();
        assertThat(notices.findByIdAndRecipient_Id(notice, other)).isEmpty();
        assertThat(notices.findByIdAndRecipient_Id(notice + 1_000_000, account)).isEmpty();
    }

    @Test
    void markingAllTouchesOnlyTheUnreadOwnNoticesAndKeepsTheOlderDates() throws Exception {
        long account = accountId(verifiedAccount());
        long other = accountId(verifiedAccount());
        long unreadA = notice(account, null);
        long unreadB = notice(account, null);
        long read = notice(account, ALREADY_READ);
        long foreign = notice(other, null);

        int changed = markAll(account, NOW);

        assertThat(changed).isEqualTo(2);
        assertThat(readAt(unreadA)).isEqualTo(NOW);
        assertThat(readAt(unreadB)).isEqualTo(NOW);
        assertThat(readAt(read)).isEqualTo(ALREADY_READ);
        assertThat(readAt(foreign)).isNull();
        assertThat(notices.countByRecipient_IdAndReadAtIsNull(account)).isZero();
    }

    @Test
    void markingAllTwiceChangesNothingTheSecondTime() throws Exception {
        long account = accountId(verifiedAccount());
        long notice = notice(account, null);

        assertThat(markAll(account, NOW)).isEqualTo(1);
        assertThat(markAll(account, NOW.plusSeconds(60))).isZero();
        assertThat(readAt(notice)).isEqualTo(NOW);
    }

    // ---- datos --------------------------------------------------------------------------------------------

    private long accountId(String phone) {
        return jdbc.queryForObject("select id from user_accounts where phone = ?", Long.class, phone);
    }

    private long notice(long recipientId, Instant readAt) {
        return jdbc.queryForObject("""
                insert into moderation_notices (recipient_id, target_type, target_id, action, reason, created_at, read_at)
                values (?, 'OFFER', '1', 'HIDE', 'Motivo', ?, ?) returning id""", Long.class, recipientId,
                Timestamp.from(CREATED), readAt == null ? null : Timestamp.from(readAt));
    }

    private Instant readAt(long noticeId) {
        Timestamp value = jdbc.queryForObject("select read_at from moderation_notices where id = ?", Timestamp.class,
                noticeId);
        return value == null ? null : value.toInstant();
    }
}
