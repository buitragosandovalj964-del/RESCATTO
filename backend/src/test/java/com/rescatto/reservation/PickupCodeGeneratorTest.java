package com.rescatto.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PickupCodeGeneratorTest {

    private final PickupCodeGenerator generator = new PickupCodeGenerator();

    @Test
    void generatesSixCharactersFromTheSafeAlphabet() {
        for (int sample = 0; sample < 2000; sample++) {
            String code = generator.next();
            assertThat(code).hasSize(6);
            assertThat(code).matches("[" + PickupCodeGenerator.ALPHABET + "]{6}");
        }
    }

    @Test
    void alphabetHasNoAmbiguousCharacters() {
        assertThat(PickupCodeGenerator.ALPHABET).doesNotContain("0", "O", "1", "I", "L");
        assertThat(PickupCodeGenerator.ALPHABET).hasSize(31);
    }

    @Test
    void codesAreEffectivelyUnique() {
        Set<String> seen = new HashSet<>();
        for (int sample = 0; sample < 20_000; sample++) {
            seen.add(generator.next());
        }
        // Con ~887 millones de combinaciones, 20 mil muestras prácticamente nunca se repiten.
        assertThat(seen.size()).isGreaterThan(19_990);
    }

    @Test
    void retriesWhenACandidateIsTaken() {
        int[] calls = {0};
        String code = generator.nextAvailable(candidate -> ++calls[0] < 4);
        assertThat(code).hasSize(6);
        assertThat(calls[0]).isEqualTo(4);
    }

    @Test
    void givesUpWhenEveryCandidateIsTaken() {
        assertThatThrownBy(() -> generator.nextAvailable(candidate -> true))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void normalizeIgnoresCaseSpacesAndDashes() {
        assertThat(PickupCodeGenerator.normalize(" ab-c d2 ")).isEqualTo("ABCD2");
        assertThat(PickupCodeGenerator.normalize(null)).isEmpty();
    }
}
