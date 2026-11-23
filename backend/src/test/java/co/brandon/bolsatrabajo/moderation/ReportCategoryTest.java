package co.brandon.bolsatrabajo.moderation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import co.brandon.bolsatrabajo.moderation.domain.ReportCategory;
import co.brandon.bolsatrabajo.moderation.domain.ReportTargetType;

class ReportCategoryTest {

    @Test
    void offerCategoriesAreTheOnesDefinedForPublications() {
        assertThat(categoriesFor(ReportTargetType.OFFER)).containsExactlyInAnyOrder(
                ReportCategory.SUSPICIOUS_OFFER, ReportCategory.FALSE_INFORMATION,
                ReportCategory.INAPPROPRIATE_CONTENT, ReportCategory.SCAM, ReportCategory.SPAM,
                ReportCategory.ILLEGAL, ReportCategory.PRIVACY, ReportCategory.OTHER);
    }

    @Test
    void userCategoriesAreTheOnesDefinedForUsers() {
        assertThat(categoriesFor(ReportTargetType.USER)).containsExactlyInAnyOrder(
                ReportCategory.IMPERSONATION, ReportCategory.HARASSMENT, ReportCategory.SUSPICIOUS_BEHAVIOR,
                ReportCategory.SCAM_ATTEMPT, ReportCategory.PRIVACY, ReportCategory.OTHER);
    }

    @Test
    void privacyAndOtherApplyToBothTargetsAndIllegalOnlyToOffers() {
        assertThat(ReportCategory.PRIVACY.appliesTo(ReportTargetType.OFFER)).isTrue();
        assertThat(ReportCategory.PRIVACY.appliesTo(ReportTargetType.USER)).isTrue();
        assertThat(ReportCategory.OTHER.appliesTo(ReportTargetType.OFFER)).isTrue();
        assertThat(ReportCategory.OTHER.appliesTo(ReportTargetType.USER)).isTrue();
        assertThat(ReportCategory.ILLEGAL.appliesTo(ReportTargetType.OFFER)).isTrue();
        assertThat(ReportCategory.ILLEGAL.appliesTo(ReportTargetType.USER)).isFalse();
    }

    @Test
    void everyCategoryAppliesToAtLeastOneTargetAndFitsTheColumn() {
        for (ReportCategory category : ReportCategory.values()) {
            assertThat(Arrays.stream(ReportTargetType.values()).anyMatch(category::appliesTo))
                    .as(category.name()).isTrue();
            assertThat(category.name().length()).as(category.name()).isLessThanOrEqualTo(24);
        }
    }

    private static Set<ReportCategory> categoriesFor(ReportTargetType type) {
        Set<ReportCategory> result = EnumSet.noneOf(ReportCategory.class);
        for (ReportCategory category : ReportCategory.values()) {
            if (category.appliesTo(type)) result.add(category);
        }
        return result;
    }
}
