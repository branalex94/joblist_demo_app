package co.brandon.bolsatrabajo.common.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** La colección expone solo {@code content} y {@code page}, sin la serialización interna de Spring. */
class PageResponseTest {
    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void containsOnlyContentAndPageFields() {
        PageResponse<String> response = PageResponse.of(new PageImpl<>(List.of("a", "b"), PageRequest.of(1, 2), 7));

        JsonNode json = mapper.valueToTree(response);

        assertThat(json.propertyNames()).containsExactlyInAnyOrder("content", "page");
        assertThat(json.get("page").propertyNames())
                .containsExactlyInAnyOrder("size", "number", "totalElements", "totalPages");
        assertThat(json.get("page").get("size").asInt()).isEqualTo(2);
        assertThat(json.get("page").get("number").asInt()).isEqualTo(1);
        assertThat(json.get("page").get("totalElements").asLong()).isEqualTo(7);
        assertThat(json.get("page").get("totalPages").asInt()).isEqualTo(4);
        assertThat(json.get("content")).hasSize(2);
    }

    @Test
    void neverExposesSpringInternals() {
        JsonNode json = mapper.valueToTree(PageResponse.of(new PageImpl<>(List.of("a"))));

        for (String internal : List.of("pageable", "sort", "empty", "first", "last", "numberOfElements")) {
            assertThat(json.has(internal)).as(internal).isFalse();
            assertThat(json.get("page").has(internal)).as("page." + internal).isFalse();
        }
    }

    @Test
    void emptyPageKeepsAnEmptyContentArray() {
        JsonNode json = mapper.valueToTree(PageResponse.of(new PageImpl<String>(List.of())));

        assertThat(json.get("content").isArray()).isTrue();
        assertThat(json.get("content")).isEmpty();
        assertThat(json.get("page").get("totalElements").asLong()).isZero();
    }
}
