package net.gazeplay.games.follow.logic;

import java.util.List;
import java.util.Objects;

/**
 * An item picked up when the player walks over it (v1 {@code EventItem}, always removed once picked).
 *
 * @param piece  where it is and its picture
 * @param effect what it does
 * @param doors  the doors it opens ({@link Effect#OPEN_DOORS})
 * @param trap   the wall it closes ({@link Effect#CLOSE_TRAP}), otherwise {@code null}
 */
public record Item(Piece piece, Effect effect, List<Piece> doors, Piece trap) {

    /** What an item does when picked. */
    public enum Effect {
        /** A coin: one goal; the last coin wins. */
        COIN,
        /** A key: opens its doors, one goal. */
        OPEN_DOORS,
        /** The ruby: one goal and the win. */
        WIN,
        /** The trap: a jail wall closes behind the player. */
        CLOSE_TRAP
    }

    public Item {
        Objects.requireNonNull(piece, "piece");
        Objects.requireNonNull(effect, "effect");
        doors = List.copyOf(doors);
    }

    static Item of(Piece piece, Effect effect) {
        return new Item(piece, effect, List.of(), null);
    }
}
