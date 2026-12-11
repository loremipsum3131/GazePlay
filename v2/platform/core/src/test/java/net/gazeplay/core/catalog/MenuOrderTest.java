package net.gazeplay.core.catalog;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class MenuOrderTest {

    private record Entry(String name, int absolutePriority, int priority) {
    }

    @Test
    void sortsByAbsolutePriorityThenPriorityThenNameAsV1() {
        Entry plain = new Entry("Bubbles", 0, 0);
        Entry earlierName = new Entry("Alpha", 0, 0);
        Entry prioritized = new Entry("Zebra", 0, 2);
        Entry absolute = new Entry("Yak", 1, 0);
        Entry moreAbsolute = new Entry("Xylophone", 2, -5);

        List<Entry> sorted = Stream.of(plain, earlierName, prioritized, absolute, moreAbsolute)
            .sorted(MenuOrder.v1(Entry::absolutePriority, Entry::priority, Entry::name))
            .toList();

        assertThat(sorted).containsExactly(moreAbsolute, absolute, prioritized, earlierName, plain);
    }
}
