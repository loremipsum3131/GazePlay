package net.gazeplay.games.soundsoflife.logic;

import java.util.List;

/**
 * The four scenes of v1 SoundsOfLife ({@code data/soundsoflife/<scene>/elements.json}), generated from the v1
 * files. Sizes are those of the v1 pictures: the layout depends on them, whatever the size of the shipped (smaller)
 * pictures.
 */
public final class Scenes {

    /** The v1 scenes ({@code SoundsOfLifeGameVariant}). */
    public enum Name {
        FARM, JUNGLE, SAVANNA, SEA
    }

    /**
     * An animal or an object that makes a sound.
     *
     * @param image  picture, in the scene's folder
     * @param width  v1 width of the picture
     * @param height v1 height of the picture
     * @param scale  v1 scale of the picture
     * @param x      centre, in background pixels
     * @param y      centre, in background pixels
     * @param sounds sounds, in the scene's folder, played in turn
     */
    public record Element(String image, double width, double height, double scale, double x, double y,
                          List<String> sounds) {

        public Element {
            sounds = List.copyOf(sounds);
        }
    }

    /**
     * A scene.
     *
     * @param folder           resource folder
     * @param backgroundWidth  v1 width of the background picture
     * @param backgroundHeight v1 height of the background picture
     * @param elements         its elements
     */
    public record Scene(String folder, double backgroundWidth, double backgroundHeight, List<Element> elements) {

        public Scene {
            elements = List.copyOf(elements);
        }
    }

    private Scenes() {
    }

    /** The scene {@code name}. */
    public static Scene of(Name name) {
        return switch (name) {
        case FARM -> new Scene("farm", 6300, 4500, List.of(
            new Element("horse.png", 366, 366, 4.4, 4900, 3400, List.of("horse.mp3", "horse2.mp3")),
            new Element("cow.png", 439, 365, 4, 3520, 2520, List.of("cow.mp3")),
            new Element("hen.png", 416, 367, 2.3, 2018, 3370, List.of("hen.mp3", "hen2.mp3")),
            new Element("pig.png", 322, 299, 3.3, 3280, 3800, List.of("pig.mp3", "pig1.mp3", "pig2.mp3")),
            new Element("rooster.png", 393, 379, 3, 1170, 3720, List.of("rooster.mp3", "rooster2.mp3")),
            new Element("sheep.png", 773, 622, 2, 1520, 2520, List.of("sheep.mp3", "sheep2.mp3", "sheep3.mp3"))));
        case JUNGLE -> new Scene("jungle", 1529, 850, List.of(
            new Element("parrot.png", 600, 1540, 0.15, 620, 200, List.of("parrot.mp3", "parrot2.mp3", "parrot3.mp3", "parrot4.mp3")),
            new Element("snake.png", 1185, 1017, 0.15, 250, 750, List.of("snake.mp3", "snake2.mp3")),
            new Element("monkey.png", 986, 948, 0.3, 500, 650, List.of("monkey.mp3")),
            new Element("jaguar.png", 1280, 640, 0.4, 1200, 720, List.of("jaguar.mp3", "jaguar2.mp3", "jaguar3.mp3")),
            new Element("elephant.png", 991, 938, 0.4, 820, 450, List.of("elephant.mp3", "elephant2.mp3", "elephant3.mp3")),
            new Element("frog.png", 390, 259, 0.3, 750, 700, List.of("frog.mp3", "frog2.mp3"))));
        case SAVANNA -> new Scene("savanna", 2777, 1804, List.of(
            new Element("crocodile.png", 1359, 453, 0.6, 1800, 1500, List.of("crocodile.mp3")),
            new Element("hyena.png", 1068, 780, 0.4, 800, 1300, List.of("hyena.mp3", "hyena2.mp3", "hyena3.mp3")),
            new Element("lion.png", 1728, 1084, 0.4, 1600, 1100, List.of("lion.mp3", "lion2.mp3", "lion3.mp3")),
            new Element("ostrich.png", 688, 1304, 0.4, 2250, 1100, List.of("ostrich.mp3", "ostrich2.mp3"))));
        case SEA -> new Scene("sea", 1280, 1024, List.of(
            new Element("bulles.png", 800, 800, 0.3, 800, 700, List.of("bulle_temp.mp3")),
            new Element("crabe.png", 800, 800, 0.3, 490, 350, List.of("plouf.mp3")),
            new Element("algue.png", 800, 800, 0.2, 630, 305, List.of("roseau_chine.mp3")),
            new Element("meduse.png", 800, 800, 0.5, 875, 350, List.of("eau_ecoulement.mp3")),
            new Element("poulpe.png", 800, 800, 0.4, 325, 750, List.of("eau_remplissage.mp3"))));
        };
    }
}
