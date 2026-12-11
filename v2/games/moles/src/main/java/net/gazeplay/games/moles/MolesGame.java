package net.gazeplay.games.moles;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.Group;
import javafx.scene.control.Label;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.util.Duration;
import net.gazeplay.games.moles.logic.Appearance;
import net.gazeplay.games.moles.logic.FieldLayout;
import net.gazeplay.games.moles.logic.MoleCycle;
import net.gazeplay.games.moles.logic.Spawner;
import net.gazeplay.sdk.BackgroundStyle;
import net.gazeplay.sdk.Game;
import net.gazeplay.sdk.GameCategory;
import net.gazeplay.sdk.GameContext;
import net.gazeplay.sdk.GazePlayGame;
import net.gazeplay.sdk.UserImages;

import java.util.ArrayList;
import java.util.List;

/**
 * Whac-a-mole (v1 {@code WhacAMole}, package {@code moles}): moles come out of ten holes; looking at a mole
 * that is out for the fixation length whacks it (a "bonk", one point) and sends it back in its hole. A mole
 * that is not whacked goes back after 2 to 4.5 s. The game never ends by itself. Gameplay identical to v1.
 */
@GazePlayGame(id = "moles", legacyName = "WhacAMole", category = GameCategory.ACTION_REACTION,
    variants = MolesVariant.class)
public final class MolesGame implements Game<MolesVariant> {

    private GameContext context;
    private final List<Mole> moles = new ArrayList<>();
    private final List<MoleCycle> cycles = new ArrayList<>();
    private final Label score = new Label();
    private int whacked;

    @Override
    public void start(GameContext gameContext, MolesVariant variant) {
        this.context = gameContext;
        FieldLayout field = new FieldLayout(context.widthProperty().get(), context.heightProperty().get());
        boolean light = context.settings().backgroundStyle() == BackgroundStyle.LIGHT;
        double brightness = Appearance.groundBrightness(context.settings().backgroundEnabled(), light);

        context.root().getChildren().add(ground(field, "images/molesGround.jpg", brightness));

        // v1 order: the ten gauges are added while the moles are created, then the moles, then the
        // transparent ground (the holes' front edge), then the score. A mole out is appended above all.
        Group burrows = new Group();
        UserImages portraits = variant == MolesVariant.USERP ? context.userImages("portraits") : null;
        for (int hole = 0; hole < FieldLayout.HOLES; hole++) {
            Image picture = portraits != null
                // v1: Portrait.createImageLibrary(random).pickRandomImage(), one per hole, in hole order.
                ? portraits.random(field.moleWidth(), field.moleHeight())
                : context.assets().image("images/bibouleMole.png");
            Mole mole = new Mole(context, hole, field.holeX(hole), field.holeY(hole), field.moleWidth(),
                field.moleHeight(), field.rise(), picture, this::moleWhacked);
            moles.add(mole);
            cycles.add(mole.cycle());
            burrows.getChildren().add(mole.burrow());
        }
        context.root().getChildren().add(burrows);
        context.root().getChildren().add(ground(field, "images/molesGroundTransparent.png", brightness));

        score.setText(Appearance.scoreText(context.translations().text("score"), whacked));
        score.setTextFill(light ? Color.BLACK : Color.WHITE);
        score.setFont(Font.font(field.height() / 14));
        score.setLineSpacing(10);
        score.setLayoutX(0.4 * field.width());
        score.setLayoutY(0.08 * field.height());
        score.getStyleClass().add("mole-score");
        context.root().getChildren().add(score);

        // v1: a java.util.Timer every 500 ms from now (first draw immediately), off the animation speed.
        Timeline ticks = context.scope().animate(new Timeline(
            new KeyFrame(Duration.millis(Spawner.TICK_MILLIS), event -> tick())));
        ticks.setCycleCount(Animation.INDEFINITE);
        tick();
        ticks.play();
    }

    private Rectangle ground(FieldLayout field, String picture, double brightness) {
        Rectangle ground = new Rectangle(0, 0, field.width(), field.height());
        ground.setFill(new ImagePattern(context.assets().image(picture)));
        ColorAdjust adjust = new ColorAdjust();
        adjust.setBrightness(brightness);
        ground.setEffect(adjust);
        return ground;
    }

    private void tick() {
        int hole = Spawner.tick(cycles, context.random());
        if (hole < 0) {
            return;
        }
        moles.get(hole).getOut();
        context.stats().addGoalsToReach(1);
    }

    private void moleWhacked() {
        whacked++;
        context.stats().goalReached();
        score.setText(Appearance.scoreText(context.translations().text("score"), whacked));
    }
}
