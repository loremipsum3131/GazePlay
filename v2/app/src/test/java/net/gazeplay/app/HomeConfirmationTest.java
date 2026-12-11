package net.gazeplay.app;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HomeConfirmationTest {

    private static final long MS = 1_000_000L;
    private final HomeConfirmation confirmation = new HomeConfirmation();

    @Test
    void aConfirmationWithoutAFirstPressDoesNothing() {
        assertThat(confirmation.confirm(5_000 * MS)).isFalse();
    }

    @Test
    void theSecondPressMustComeWithinTheWindow() {
        confirmation.ask(0);
        assertThat(confirmation.offered(2_900 * MS)).isTrue();
        assertThat(confirmation.confirm(1_000 * MS)).isTrue();
        // Used once.
        assertThat(confirmation.confirm(1_200 * MS)).isFalse();

        confirmation.ask(10_000 * MS);
        assertThat(confirmation.confirm(13_500 * MS)).as("too late").isFalse();
        assertThat(confirmation.offered(13_500 * MS)).isFalse();
    }

    @Test
    void aDoubleClickIsNotADecision() {
        confirmation.ask(0);
        assertThat(confirmation.confirm(100 * MS)).isFalse();
        assertThat(confirmation.confirm(400 * MS)).isTrue();
    }
}
