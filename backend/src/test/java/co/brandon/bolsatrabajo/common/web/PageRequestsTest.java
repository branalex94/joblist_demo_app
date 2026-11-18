package co.brandon.bolsatrabajo.common.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;

/** El orden de un listado es siempre válido y determinista, y un orden desconocido es 400. */
class PageRequestsTest {
    private static final Sort BY_CREATION = Sort.by(Sort.Direction.DESC, "createdAt");

    @Test
    void withoutSortUsesTheListingDefaultWithIdAsTiebreaker() {
        Pageable resolved = PageRequests.resolve(PageRequest.of(2, 10), BY_CREATION);

        assertThat(resolved.getPageNumber()).isEqualTo(2);
        assertThat(resolved.getPageSize()).isEqualTo(10);
        assertThat(resolved.getSort().toList()).extracting(Sort.Order::getProperty).containsExactly("createdAt", "id");
        assertThat(resolved.getSort().getOrderFor("createdAt").getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void requestedSortReplacesTheDefaultAndStillGetsTheTiebreaker() {
        Pageable resolved = PageRequests.resolve(PageRequest.of(0, 20, Sort.by("createdAt")), BY_CREATION);

        assertThat(resolved.getSort().getOrderFor("createdAt").getDirection()).isEqualTo(Sort.Direction.ASC);
        assertThat(resolved.getSort().getOrderFor("id")).isNotNull();
    }

    @Test
    void doesNotDuplicateAnExplicitIdOrder() {
        Pageable resolved = PageRequests.resolve(PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "id")),
                BY_CREATION);

        assertThat(resolved.getSort().toList()).hasSize(1);
        assertThat(resolved.getSort().getOrderFor("id").getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void unknownSortPropertyIsAnInvalidParameter() {
        assertThatThrownBy(() -> PageRequests.resolve(PageRequest.of(0, 20, Sort.by("zzz")), BY_CREATION))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.errorCode()).isEqualTo(ErrorCode.INVALID_PARAMETER);
                    assertThat(exception.details()).extracting("field").containsExactly("sort");
                });
    }

    @Test
    void listingSpecificWhitelistReplacesTheDefaultOne() {
        Set<String> allowed = Set.of("title", "id");

        assertThat(PageRequests.resolve(PageRequest.of(0, 5, Sort.by("title")), BY_CREATION, allowed).getSort()
                .getOrderFor("title")).isNotNull();
        assertThatThrownBy(() -> PageRequests.resolve(PageRequest.of(0, 5, Sort.by("createdAt")), BY_CREATION, allowed))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void consecutivePagesKeepTheSameOrderDefinition() {
        Pageable first = PageRequests.resolve(PageRequest.of(0, 10), BY_CREATION);
        Pageable second = PageRequests.resolve(PageRequest.of(1, 10), BY_CREATION);

        assertThat(first.getSort()).isEqualTo(second.getSort());
    }
}
