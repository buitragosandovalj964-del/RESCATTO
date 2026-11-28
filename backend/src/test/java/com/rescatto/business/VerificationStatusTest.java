package com.rescatto.business;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Máquina de estados de la verificación: prueba unitaria pura, sin Spring ni BD. */
class VerificationStatusTest {

    @Test
    void allowsExactlyTheDocumentedTransitions() {
        assertThat(VerificationStatus.PENDING.allowedTargets())
                .containsExactlyInAnyOrder(VerificationStatus.VERIFIED, VerificationStatus.REJECTED);
        assertThat(VerificationStatus.VERIFIED.allowedTargets()).containsExactly(VerificationStatus.SUSPENDED);
        assertThat(VerificationStatus.REJECTED.allowedTargets()).containsExactly(VerificationStatus.PENDING);
        assertThat(VerificationStatus.SUSPENDED.allowedTargets()).containsExactly(VerificationStatus.VERIFIED);
    }

    @Test
    void noStateCanTransitionToItself() {
        for (VerificationStatus status : VerificationStatus.values()) {
            assertThat(status.canTransitionTo(status)).as(status.name()).isFalse();
        }
    }

    @Test
    void aRejectedBusinessCannotJumpStraightToVerified() {
        Set<VerificationStatus> forbidden = EnumSet.of(VerificationStatus.VERIFIED, VerificationStatus.SUSPENDED);
        for (VerificationStatus target : forbidden) {
            assertThat(VerificationStatus.REJECTED.canTransitionTo(target)).isFalse();
        }
    }
}
