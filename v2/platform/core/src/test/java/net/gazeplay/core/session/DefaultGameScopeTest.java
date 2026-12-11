package net.gazeplay.core.session;

import javafx.beans.property.SimpleIntegerProperty;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Scope behaviour that needs no JavaFX toolkit (properties only). */
class DefaultGameScopeTest {

    @Test
    void releasesInReverseOrderAndIsolatesFailures() {
        List<String> order = new ArrayList<>();
        DefaultGameScope scope = new DefaultGameScope();
        scope.onClose(() -> order.add("first"));
        scope.onClose(() -> {
            throw new IllegalStateException("boom");
        });
        scope.onClose(() -> order.add("last"));

        scope.close();

        assertThat(order).containsExactly("last", "first");
        assertThat(scope.size()).isZero();
        assertThat(scope.isClosed()).isTrue();
    }

    @Test
    void listenersAreRemovedOnClose() {
        SimpleIntegerProperty property = new SimpleIntegerProperty();
        List<Integer> seen = new ArrayList<>();
        DefaultGameScope scope = new DefaultGameScope();
        scope.listen(property, (observable, oldValue, newValue) -> seen.add(newValue.intValue()));

        property.set(1);
        scope.close();
        property.set(2);

        assertThat(seen).containsExactly(1);
    }

    @Test
    void nothingCanBeAttachedToAClosedScope() {
        SimpleIntegerProperty property = new SimpleIntegerProperty();
        DefaultGameScope scope = new DefaultGameScope();
        scope.close();

        assertThatThrownBy(() -> scope.listen(property, (o, a, b) -> { })).isInstanceOf(IllegalStateException.class);
        property.set(3); // the listener was not attached: no exception, nothing to release
        assertThat(scope.size()).isZero();
    }
}
