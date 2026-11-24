package co.brandon.bolsatrabajo.moderation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import co.brandon.bolsatrabajo.moderation.domain.ModerationNotice;

class ModerationNoticeTest {
    private static final Instant CREATED = Instant.parse("2026-11-20T10:00:00Z");
    private static final Instant FIRST_READ = Instant.parse("2026-11-21T10:00:00Z");

    private ModerationNotice notice() {
        return new ModerationNotice(null, "OFFER", "7", "HIDE", "Motivo", CREATED);
    }

    @Test
    void aNewNoticeIsUnread() {
        assertThat(notice().getReadAt()).isNull();
    }

    @Test
    void markingItReadSetsTheReadDate() {
        ModerationNotice notice = notice();

        notice.markRead(FIRST_READ);

        assertThat(notice.getReadAt()).isEqualTo(FIRST_READ);
    }

    @Test
    void markingItReadAgainKeepsTheOriginalDate() {
        ModerationNotice notice = notice();
        notice.markRead(FIRST_READ);

        notice.markRead(FIRST_READ.plusSeconds(3600));

        assertThat(notice.getReadAt()).isEqualTo(FIRST_READ);
    }
}
