package game;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import javafx.scene.input.KeyCode;

import game.Model.Bullet;
import game.Model.Invader;
import game.Model.Ship;

/**
 * The rules of the game, to be replaced when building another one: a ship hunts an invader that
 * walks to the right for ever. What the player does becomes what the ship and its bullets want, and
 * here it is decided what happens when things touch, with the points and the lives. How each thing
 * looks, moves and sounds is in its own class: {@link Ship}, {@link Invader} and {@link Bullet}.
 * W or UP thrusts, the mouse steers, and its button or SPACE fires.
 */
final class Simulation {
    private final Ship ship;
    private final Invader invader;
    /** The bullets in flight. */
    private final List<Bullet> bullets = new ArrayList<>();
    private final Scoreboard scoreboard;
    private int points;
    private int lives = 3;
    private final Sound sound;
    private final Set<KeyCode> keys = EnumSet.noneOf(KeyCode.class);
    private int mouseColumn;
    private int mouseRow;
    private boolean mouseKnown;
    /** Whether a mouse button is held down right now. */
    private boolean mouseDown;

    Simulation(CellGrid cells, Sound sound) {
        this.sound = sound;
        cells.fill(Palette.BACKGROUND.getIndex());
        sound.stopAll();
        Invader.MARCH.rewind();
        scoreboard = new Scoreboard(cells);
        ship = new Ship(cells, sound);
        ship.place(0, cells.rows() / 2);
        invader = new Invader(cells, 0, ship, sound);
        invader.start(0, cells.rows() / 6);
        // The ship runs into an invader: both explode, and it costs a life.
        ship.onCollision(List.of(invader), hit -> {
            lives--;
            ship.explode();
            ((Invader) hit).implode();
        });
        // A bullet reaches the invader: both disappear, and it gives points.
        invader.onCollision(bullets, hit -> {
            points += 10;
            bullets.remove(hit);
            invader.implode();
        });
    }

    void step(long iterations) {
        if (isOver()) {
            sound.stopAll();
            return;
        }
        steer();
        // Each one moves after those it looks for: the invader looks for bullets, and the ship for
        // the invader. So it finds them where they are going to be painted.
        for (Bullet bullet : bullets) {
            bullet.step(iterations);
        }
        bullets.removeIf(Model::hasCrossedEdge);
        invader.step(iterations);
        ship.step(iterations);
        fire(iterations);
    }

    /** The game ends with the last life, once the implosion has been seen. */
    private boolean isOver() {
        return lives == 0 && !invader.isImploding();
    }

    /**
     * What the player does becomes what the ship and the bullets want; they get there at their own
     * pace. The bullets always go forwards, along the line that joins them with the mouse.
     */
    private void steer() {
        ship.thrust(thrusting());
        if (mouseKnown) {
            ship.aimAt(mouseColumn, mouseRow);
            for (Bullet bullet : bullets) {
                bullet.aimAlong(mouseColumn, mouseRow);
            }
        }
    }

    /** While the player fires, a bullet leaves towards the mouse each time the ship can. */
    private void fire(long iterations) {
        if (firing() && ship.canFire(iterations)) {
            Bullet bullet = ship.fire(iterations);
            if (mouseKnown) {
                bullet.faceAlong(mouseColumn, mouseRow);
            }
            bullets.add(bullet);
        }
    }

    /** Keys held down right now; the shell only forwards the events. */
    void keyPressed(KeyCode key) {
        keys.add(key);
    }

    void keyReleased(KeyCode key) {
        keys.remove(key);
    }

    private boolean thrusting() {
        return keys.contains(KeyCode.UP) || keys.contains(KeyCode.W);
    }

    private boolean firing() {
        return mouseDown || keys.contains(KeyCode.SPACE);
    }

    /** Mouse position in cells; the shell only forwards the events. */
    void mouseMoved(int column, int row) {
        mouseColumn = column;
        mouseRow = row;
        mouseKnown = true;
    }

    void mousePressed() {
        mouseDown = true;
    }

    void mouseReleased() {
        mouseDown = false;
    }

    /** Paints the models, and the scoreboard on top, over the background the grid has just painted. */
    void paint() {
        invader.paint();
        for (Bullet bullet : bullets) {
            bullet.paint();
        }
        ship.paint();
        scoreboard.paint(points, lives, ship.ammo());
    }
}