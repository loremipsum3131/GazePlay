package net.gazeplay.games.simon;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class SimonVariantTest {

    @Test
    void v1TabsAndNoteLimits() {
        assertThat(Arrays.stream(SimonVariant.values()).map(SimonVariant::group))
            .containsExactly("CLASSIC", "CLASSIC", "CLASSIC", "COPY", "MULTIPLAYER");
        assertThat(Arrays.stream(SimonVariant.values()).mapToInt(SimonVariant::noteLimit))
            .containsExactly(10, 22, 33, 33, 33);
    }
}
