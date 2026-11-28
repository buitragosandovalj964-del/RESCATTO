package com.rescatto.listing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import org.junit.jupiter.api.Test;

/** Máquina de estados de la publicación: prueba unitaria pura. */
class ListingStatusTest {

    @Test
    void allowsExactlyTheDocumentedTransitions() {
        assertThat(ListingStatus.DRAFT.allowedTargets())
                .containsExactlyInAnyOrder(ListingStatus.ACTIVE, ListingStatus.CANCELLED);
        assertThat(ListingStatus.ACTIVE.allowedTargets()).containsExactlyInAnyOrder(
                ListingStatus.DRAFT, ListingStatus.SOLD_OUT, ListingStatus.COMPLETED,
                ListingStatus.EXPIRED, ListingStatus.CANCELLED);
        assertThat(ListingStatus.SOLD_OUT.allowedTargets()).containsExactlyInAnyOrder(
                ListingStatus.ACTIVE, ListingStatus.COMPLETED, ListingStatus.EXPIRED, ListingStatus.CANCELLED);
    }

    @Test
    void finalStatesHaveNoWayOut() {
        for (ListingStatus finalStatus : EnumSet.of(
                ListingStatus.COMPLETED, ListingStatus.EXPIRED, ListingStatus.CANCELLED)) {
            assertThat(finalStatus.isFinal()).as(finalStatus.name()).isTrue();
            assertThat(finalStatus.allowedTargets()).isEmpty();
        }
    }

    @Test
    void nonFinalStatesAreNotFinalAndNoStateTransitionsToItself() {
        for (ListingStatus status : ListingStatus.values()) {
            assertThat(status.canTransitionTo(status)).as(status.name()).isFalse();
        }
        assertThat(ListingStatus.DRAFT.isFinal()).isFalse();
        assertThat(ListingStatus.ACTIVE.isFinal()).isFalse();
        assertThat(ListingStatus.SOLD_OUT.isFinal()).isFalse();
    }

    @Test
    void aDraftCannotJumpToSoldOutOrFinishedStates() {
        assertThat(ListingStatus.DRAFT.canTransitionTo(ListingStatus.SOLD_OUT)).isFalse();
        assertThat(ListingStatus.DRAFT.canTransitionTo(ListingStatus.COMPLETED)).isFalse();
        assertThat(ListingStatus.DRAFT.canTransitionTo(ListingStatus.EXPIRED)).isFalse();
    }

    @Test
    void onlyActiveListingsAreReservable() {
        for (ListingStatus status : ListingStatus.values()) {
            assertThat(status.isReservable()).as(status.name()).isEqualTo(status == ListingStatus.ACTIVE);
        }
    }
}
