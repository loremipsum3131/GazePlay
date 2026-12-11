package net.gazeplay.games.whereisit.logic;

/**
 * The kinds of round of the WhereIsIt games (v1 {@code WhereIsItGameType}, without {@code CUSTOMIZED}, whose
 * pictures come from the user's folder and which stays on the GazePlay 1.x bridge). Each type names the v1
 * resources folder (used by the v1 variant filter, see {@link RoundPlanner}) and the v1 variant of its
 * {@code variants.json}.
 */
public enum GameType {
    FIND_ODD("whereisit-odd-one-out", "findTheOddOneOut", "NoVariant", Kind.ODD_ONE_OUT),

    ANIMALS_FARM("whereisit-animal", "whereIsTheAnimal", "Farm", Kind.PICTURES),
    ANIMALS_FOREST("whereisit-animal", "whereIsTheAnimal", "Forest", Kind.PICTURES),
    ANIMALS_SAVANNA("whereisit-animal", "whereIsTheAnimal", "Savanna", Kind.PICTURES),
    ANIMALS_BIRDS("whereisit-animal", "whereIsTheAnimal", "Birds", Kind.PICTURES),
    ANIMALS_MARITIME("whereisit-animal", "whereIsTheAnimal", "Maritime", Kind.PICTURES),
    ANIMALS_ALL("whereisit-animal", "whereIsTheAnimal", "AllAnimals", Kind.PICTURES),
    ANIMALS_DYNAMIC("whereisit-animal", "whereIsTheAnimalDynamic", "Dynamic", Kind.DYNAMIC),

    COLORS_EASY("whereisit-color", "whereIsTheColor", "Easy", Kind.COLORS),
    COLORS_NORMAL("whereisit-color", "whereIsTheColor", "Normal", Kind.COLORS),
    COLORS_HARD("whereisit-color", "whereIsTheColor", "Hard", Kind.COLORS),

    FLAGS_MOST_FAMOUS("whereisit-flag", "whereIsTheFlag", "MostFamous", Kind.PICTURES),
    FLAGS_AFRICA("whereisit-flag", "whereIsTheFlag", "Africa", Kind.PICTURES),
    FLAGS_AMERICA("whereisit-flag", "whereIsTheFlag", "America", Kind.PICTURES),
    FLAGS_ASIA("whereisit-flag", "whereIsTheFlag", "Asia", Kind.PICTURES),
    FLAGS_EUROPE("whereisit-flag", "whereIsTheFlag", "Europe", Kind.PICTURES),
    FLAGS_ALL("whereisit-flag", "whereIsTheFlag", "AllFlags", Kind.PICTURES),

    LETTERS_VOWELS("whereisit-letter", "whereIsTheLetter", "Vowels", Kind.PICTURES),
    LETTERS_CONSONANTS("whereisit-letter", "whereIsTheLetter", "Consonants", Kind.PICTURES),
    LETTERS_ALL("whereisit-letter", "whereIsTheLetter", "AllLetters", Kind.PICTURES),

    NUMBERS("whereisit-number", "whereIsTheNumber", "NoVariant", Kind.PICTURES),

    SHAPES_EASY("whereisit-shape", "whereIsTheShape", "Easy", Kind.PICTURES),
    SHAPES_NORMAL("whereisit-shape", "whereIsTheShape", "Normal", Kind.PICTURES),
    SHAPES_HARD("whereisit-shape", "whereIsTheShape", "Hard", Kind.PICTURES),

    SOUNDS_ANIMALS("whereisit-sound", "whereIsTheSound", "Animals", Kind.SOUNDS),
    SOUNDS_INSTRUMENTS("whereisit-sound", "whereIsTheSound", "Instruments", Kind.SOUNDS),
    SOUNDS_ALL("whereisit-sound", "whereIsTheSound", "AllSounds", Kind.SOUNDS);

    /** How a round of the type is built and shown. */
    public enum Kind {
        /** One folder per card; the winner's folder names the question and its spoken question. */
        PICTURES,
        /** As {@link #PICTURES}, the pictures stretched to fill their card (v1 "COLORS" types). */
        COLORS,
        /** As {@link #PICTURES}, the question is "listen" and the sound of the winner's folder is played. */
        SOUNDS,
        /** Every card shows a picture of one folder, except the winner (another folder); no spoken question. */
        ODD_ONE_OUT,
        /** The winner is a cat; the other cards show one animal of the current level (v1 ANIMALS_DYNAMIC). */
        DYNAMIC
    }

    private final String gameId;
    private final String legacyDirectory;
    private final String legacyVariant;
    private final Kind kind;

    GameType(String gameId, String legacyDirectory, String legacyVariant, Kind kind) {
        this.gameId = gameId;
        this.legacyDirectory = legacyDirectory;
        this.legacyVariant = legacyVariant;
        this.kind = kind;
    }

    /** Id of the game whose resources hold the pictures and sounds of this type. */
    public String gameId() {
        return gameId;
    }

    /** v1 resources folder ({@code data/<folder>}), on which the v1 variant filter matched. */
    public String legacyDirectory() {
        return legacyDirectory;
    }

    /** v1 variant name, a key of the v1 {@code variants.json}. */
    public String legacyVariant() {
        return legacyVariant;
    }

    public Kind kind() {
        return kind;
    }
}
