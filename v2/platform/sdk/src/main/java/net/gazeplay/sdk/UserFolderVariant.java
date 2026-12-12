package net.gazeplay.sdk;

import java.util.regex.Pattern;

/**
 * Optional interface of a variant enum whose variants are chosen among the user's folders, listed when the variant
 * screen opens (v1 gazeplayEval: one variant per folder of {@code <files directory>/evals/}). A variant that
 * returns a folder is replaced on the variant screen by one tile per sub-folder of
 * {@code <files directory>/<userFolder()>/} (v1 {@code FILE_DIR}), labelled with the folder's name, in alphabetical
 * order; the game reads the chosen one with {@link GameContext#variantFolder()} and its files with
 * {@link GameContext#variantFiles()} (or {@link GameContext#userFiles(String)}). Enum variants stay enums: statistics record the enum name, as for any game.
 * <pre>{@code
 * public enum EvalVariant implements UserFolderVariant {
 *     CUSTOM;
 *     public String userFolder() { return "evals"; }
 * }
 * }</pre>
 * The application lists the folders in the background (never the game's code), only the names matching
 * {@link UserFiles#NAME_PATTERN}, at most {@link #MAX_FOLDERS}; when there is none, the screen says where to put
 * them. A variant cannot take both a folder and a number ({@link NumberedVariant}).
 */
public interface UserFolderVariant {

    /** Allowed folders: letters, digits, {@code _} and {@code -}. */
    Pattern FOLDER_PATTERN = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    /** Most sub-folders offered. */
    int MAX_FOLDERS = 200;

    /**
     * The folder of the user's files directory whose sub-folders are offered with this variant
     * ({@link #FOLDER_PATTERN}), or {@code null} when this variant is a plain one.
     */
    String userFolder();

    /**
     * A v1 setting of the profile ({@link GameStorage#V1_SETTING_PATTERN}) holding the absolute path of the one folder
     * v1 used for this game (v1 WhereIsIt: {@code WHERE_IS_IT_DIR}), or {@code null} (the default): none. When it names
     * an existing folder, that folder is offered too, first, labelled with its name, and it is the folder of
     * {@link GameContext#variantFiles()} when the game was started without a chosen folder (command line). The folder
     * is only read, as the files directory is; its path is never shown in the logs.
     */
    default String legacyFolderSetting() {
        return null;
    }
}
