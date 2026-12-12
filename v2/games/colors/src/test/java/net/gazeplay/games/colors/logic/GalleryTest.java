package net.gazeplay.games.colors.logic;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class GalleryTest {

    @Test
    void startingOnTheDefaultPictureFollowsTheList() {
        Gallery gallery = new Gallery();
        assertThat(gallery.startOnDefault()).isEqualTo("draw-flower.png");
        assertThat(gallery.next()).isEqualTo("draw-cupcake.png");
        assertThat(gallery.next()).isEqualTo("draw-dolphin.png");
        assertThat(gallery.previous()).isEqualTo("draw-cupcake.png");
        assertThat(gallery.previous()).isEqualTo("draw-flower.png");
        assertThat(gallery.previous()).isEqualTo("draw-hellokitty.png");
        assertThat(gallery.index()).isEqualTo(16);
        assertThat(gallery.next()).isEqualTo("draw-flower.png");
    }

    @Test
    void afterTheCaregiversPictureTheFirstMoveShowsTheDefaultPicture() {
        Gallery next = new Gallery();
        assertThat(next.next()).isEqualTo("draw-flower.png");
        assertThat(next.index()).isEqualTo(1);
        assertThat(next.next()).isEqualTo("draw-dolphin.png");

        Gallery previous = new Gallery();
        assertThat(previous.previous()).isEqualTo("draw-flower.png");
        assertThat(previous.index()).isEqualTo(16);
        assertThat(previous.previous()).isEqualTo("draw-sunmoon.png");
    }

    @Test
    void theWholeListComesBack() {
        Gallery gallery = new Gallery();
        gallery.startOnDefault();
        for (int i = 1; i < Gallery.PICTURES.size(); i++) {
            assertThat(gallery.next()).isEqualTo(Gallery.PICTURES.get(i));
        }
        assertThat(gallery.next()).isEqualTo(Gallery.DEFAULT_PICTURE);
        assertThat(Gallery.PICTURES).hasSize(17).doesNotHaveDuplicates();
    }

    @Test
    void theSavedStateGivesTheFirstPicture() {
        assertThat(Gallery.startPicture(Optional.empty())).isEqualTo(Gallery.StartPicture.V1_SETTING);
        assertThat(Gallery.startPicture(Optional.of("caregiver"))).isEqualTo(Gallery.StartPicture.SAVED);
        assertThat(Gallery.startPicture(Optional.of("default\n"))).isEqualTo(Gallery.StartPicture.DEFAULT);
        assertThat(Gallery.startPicture(Optional.of("garbage"))).isEqualTo(Gallery.StartPicture.V1_SETTING);
    }
}
