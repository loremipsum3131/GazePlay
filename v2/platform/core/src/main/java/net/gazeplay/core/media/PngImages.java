package net.gazeplay.core.media;

import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;

/**
 * Pictures written as PNG files without blocking the JavaFX thread: {@link #copy} takes the pixels of a JavaFX
 * picture (JavaFX thread, a plain array copy), {@link #write} encodes them and writes them (any thread). Uses
 * {@code java.desktop} ({@code ImageIO}), already in the runtime image; no {@code javafx.swing}.
 */
public final class PngImages {

    private PngImages() {
    }

    /** The pixels of a picture, ARGB, row by row. Immutable once created (the array is never handed out). */
    public static final class Pixels {
        private final int width;
        private final int height;
        private final int[] argb;

        private Pixels(int width, int height, int[] argb) {
            this.width = width;
            this.height = height;
            this.argb = argb;
        }

        public int width() {
            return width;
        }

        public int height() {
            return height;
        }

        /** A JavaFX picture of these pixels (any thread). */
        public Image toImage() {
            WritableImage image = new WritableImage(width, height);
            image.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), argb, 0, width);
            return image;
        }
    }

    /**
     * Copies the pixels of {@code image}.
     *
     * @param maxPixels largest number of pixels accepted
     * @throws IllegalArgumentException when the picture is not loaded, is empty, has no pixels to read or is larger
     *                                  than {@code maxPixels}
     */
    public static Pixels copy(Image image, long maxPixels) {
        Objects.requireNonNull(image, "image");
        if (image.isError() || image.getProgress() < 1) {
            throw new IllegalArgumentException("The picture is not loaded");
        }
        int width = (int) image.getWidth();
        int height = (int) image.getHeight();
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Empty picture");
        }
        if ((long) width * height > maxPixels) {
            throw new IllegalArgumentException("Picture of " + width + " x " + height + " larger than " + maxPixels
                + " pixels");
        }
        PixelReader reader = image.getPixelReader();
        if (reader == null) {
            throw new IllegalArgumentException("The pixels of the picture cannot be read");
        }
        int[] argb = new int[width * height];
        reader.getPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), argb, 0, width);
        return new Pixels(width, height, argb);
    }

    /** Encodes {@code pixels} as PNG into {@code out}. */
    public static void write(Pixels pixels, OutputStream out) throws IOException {
        BufferedImage buffered = new BufferedImage(pixels.width, pixels.height, BufferedImage.TYPE_INT_ARGB);
        buffered.setRGB(0, 0, pixels.width, pixels.height, pixels.argb, 0, pixels.width);
        if (!ImageIO.write(buffered, "png", out)) {
            throw new IOException("No PNG writer");
        }
    }

    /**
     * Writes {@code pixels} as PNG to {@code target}, atomically: a temporary file of the same folder, then a move
     * over {@code target} (a crash never leaves half a picture). Nothing is written anywhere else.
     */
    public static void writeAtomically(Pixels pixels, Path target) throws IOException {
        Path folder = Objects.requireNonNull(target.toAbsolutePath().getParent(), "folder");
        Path temporary = Files.createTempFile(folder, ".gazeplay-", ".tmp");
        try {
            try (OutputStream out = Files.newOutputStream(temporary)) {
                write(pixels, out);
            }
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
