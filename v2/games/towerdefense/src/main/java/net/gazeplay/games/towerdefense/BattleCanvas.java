package net.gazeplay.games.towerdefense;

import javafx.beans.binding.DoubleExpression;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import net.gazeplay.games.towerdefense.logic.Battle;
import net.gazeplay.games.towerdefense.logic.Enemy;
import net.gazeplay.games.towerdefense.logic.Projectile;
import net.gazeplay.games.towerdefense.logic.TileMap;
import net.gazeplay.games.towerdefense.logic.Tower;
import net.gazeplay.sdk.GameContext;

import java.util.EnumMap;
import java.util.Map;

/** v1 {@code GameCanvas}: the terrain, the enemies with their health bars, the towers and the projectiles. */
final class BattleCanvas extends Canvas {

    private final Battle battle;
    private final DoubleExpression tileWidth;
    private final DoubleExpression tileHeight;
    private final Map<Enemy.Kind, Image> enemyImages = new EnumMap<>(Enemy.Kind.class);
    private final Map<Tower.Kind, Image> towerImages = new EnumMap<>(Tower.Kind.class);
    private final Image missile;
    private final Image dirt;
    private final Image grass;
    private final Image towerBase;
    private final Image castle;
    private final Image arrow1;
    private final Image arrow2;
    private final Image explosion;
    /** v1 {@code arrowTick}: the start arrow blinks every 30 drawings. */
    private int arrowTick;

    BattleCanvas(GameContext context, Battle battle, DoubleExpression tileWidth, DoubleExpression tileHeight) {
        this.battle = battle;
        this.tileWidth = tileWidth;
        this.tileHeight = tileHeight;
        for (Enemy.Kind kind : Enemy.Kind.values()) {
            enemyImages.put(kind, context.assets().image("images/" + kind.image() + ".png"));
        }
        for (Tower.Kind kind : Tower.Kind.values()) {
            towerImages.put(kind, context.assets().image("images/" + kind.image() + ".png"));
        }
        missile = context.assets().image("images/missile.png");
        dirt = context.assets().image("images/dirt.png");
        grass = context.assets().image("images/grass.png");
        towerBase = context.assets().image("images/towerBase.png");
        castle = context.assets().image("images/castle.png");
        arrow1 = context.assets().image("images/arrow1.png");
        arrow2 = context.assets().image("images/arrow2.png");
        explosion = context.assets().image("images/explosion.png");
    }

    /** v1 {@code draw}. */
    void draw() {
        GraphicsContext gc = getGraphicsContext2D();
        gc.clearRect(0, 0, getWidth(), getHeight());
        double width = tileWidth.get();
        double height = tileHeight.get();
        drawTerrain(gc, width, height);
        drawEnemies(gc, width, height);
        drawTowers(gc, width, height);
        drawProjectiles(gc, width, height);
    }

    private void drawTerrain(GraphicsContext gc, double width, double height) {
        TileMap map = battle.map();
        for (int row = 0; row < map.rows(); row++) {
            for (int column = 0; column < map.columns(); column++) {
                Image image = switch (map.tile(column, row)) {
                    case TileMap.ROAD -> dirt;
                    case TileMap.TURRET -> towerBase;
                    case TileMap.START -> arrowTick++ % 60 > 30 ? arrow1 : arrow2;
                    case TileMap.END -> castle;
                    default -> grass;
                };
                gc.drawImage(image, width * column, height * row, width, height);
            }
        }
    }

    private void drawEnemies(GraphicsContext gc, double width, double height) {
        for (Enemy enemy : battle.enemies()) {
            double x = enemy.x() * width;
            double y = enemy.y() * height;
            gc.save();
            gc.translate(enemy.centerX() * width, enemy.centerY() * height);
            gc.rotate(enemy.rotation());
            gc.drawImage(enemyImages.get(enemy.kind()), -width / 2, -height / 2, width, height);
            gc.restore();

            gc.setFill(Color.WHITE);
            double barHeight = height / 10;
            gc.fillRect(x, y - barHeight, width, barHeight);
            gc.setFill(Color.GREEN);
            gc.fillRect(x, y - barHeight, width * enemy.relativeHealth(), barHeight);
        }
    }

    private void drawTowers(GraphicsContext gc, double width, double height) {
        for (Tower tower : battle.towers()) {
            gc.save();
            gc.translate(tower.centerX() * width, tower.centerY() * height);
            gc.rotate(tower.rotation());
            gc.drawImage(towerImages.get(tower.kind()), -width / 2, -height / 2, width, height);
            gc.restore();
        }
    }

    private void drawProjectiles(GraphicsContext gc, double width, double height) {
        for (Projectile projectile : battle.projectiles()) {
            if (projectile.isMissile()) {
                if (projectile.isActive()) {
                    gc.save();
                    gc.translate((projectile.x() + 0.5) * width, (projectile.y() + 0.5) * height);
                    gc.rotate(projectile.rotation());
                    gc.drawImage(missile, -width / 2, -height / 2, width, height);
                    gc.restore();
                } else {
                    // v1: the 96 px pictures of the sprite, drawn 1.5 tile high and wide (height and width swapped).
                    gc.drawImage(explosion, 96.0 * projectile.frameIndex(), 0, 96, 96, projectile.x() * width,
                        projectile.y() * height, height * 1.5, width * 1.5);
                }
            } else {
                gc.setFill(Color.WHITE);
                gc.fillOval(projectile.x() * width, projectile.y() * height, projectile.size() * height,
                    projectile.size() * width);
            }
        }
    }
}
