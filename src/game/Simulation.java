package game;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import javafx.scene.input.KeyCode;

import game.Model.Bullet;
import game.Model.Invader;
import game.Model.Invader1;
import game.Model.Invader2;
import game.Model.Invader3;
import game.Model.Invader4;
import game.Model.Invader5;
import game.Model.Invader6;
import game.Model.Ship;

/**
 * The rules of the game, to be replaced when building another one: a ship hunts rows of invaders,
 * five of each class, a class to a row, one row below another, and they all march together along
 * their path. What the player does becomes what the ship and its bullets want, and here it is
 * decided what happens when things touch, with the points and the lives. How each thing looks,
 * moves and sounds is in its own class: {@link Ship}, {@link Invader} with its classes and
 * {@link Bullet}. W or UP thrusts, the mouse steers, and its button or SPACE fires.
 */
final class Simulation {
    /** Invaders in each row; each class has its own row. */
    private static final int INVADERS_PER_ROW = 5;

    private final Ship ship;
    /** Every invader, row after row, from the top one to the bottom one. */
    private final List<Invader> invaders = new ArrayList<>();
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
        placeInvaders(cells);
        // The ship runs into an invader: both explode, and it costs a life.
        ship.onCollision(invaders, hit -> {
            lives--;
            ship.setState(Ship.State.EXPLODING);
            ((Invader) hit).setState(Invader.State.EXPLODING);
        });
        // A bullet reaches an invader: both disappear, and it gives points.
        for (Invader invader : invaders) {
            invader.onCollision(ship.bullets, hit -> {
                points += invader.points;
                ((Bullet) hit).setState(Bullet.State.RELOADING);
                invader.setState(Invader.State.EXPLODING);
            });
        }
    }

    /** A row of invaders of each class, one row below another, with half an invader between them. */
    private void placeInvaders(CellGrid cells) {
        int rows = Drawings.INVADERS.length;
        int left = cells.columns() / (INVADERS_PER_ROW + 1);
        int top = cells.rows() / (rows + 1);
        for (int row = 0; row < rows; row++) {
            for (int i = 0; i < INVADERS_PER_ROW; i++) {
                Invader invader = newInvader(row, cells, sound, invaders);
                int spacing = 3 * invader.radius();    // its width and half of it
                invader.place(left + i * spacing, top + row * spacing);
                invaders.add(invader);
            }
        }
    }

    /** The invader of one class, from the top row to the bottom one; see {@link Drawings#INVADERS}. */
    private static Invader newInvader(int kind, CellGrid cells, Sound sound, List<Invader> invaders) {
        return switch (kind) {
            case 0 -> new Invader1(cells, sound, invaders);
            case 1 -> new Invader2(cells, sound, invaders);
            case 2 -> new Invader3(cells, sound, invaders);
            case 3 -> new Invader4(cells, sound, invaders);
            case 4 -> new Invader5(cells, sound, invaders);
            case 5 -> new Invader6(cells, sound, invaders);
            default -> throw new IllegalArgumentException("There is no invader of class " + kind);
        };
    }

    void step(long iterations) {
        if (isOver()) {
            sound.stopAll();
            return;
        }
        steer();
        // Each one moves after those it looks for: the invaders look for bullets, and the ship for
        // the invaders. So it finds them where they are going to be painted.
        for (Bullet bullet : ship.bullets) {
            bullet.step(iterations);
        }
        boolean marched = false;
        for (Invader invader : invaders) {
            marched |= invader.step(iterations);
        }
        invaders.removeIf(invader -> invader.state() == Invader.State.GONE);    // their explosion ended
        if (marched) {
            Invader.MARCH.playNext(sound);    // they move together, so the march sounds once
        }
        ship.step(iterations);
        fire(iterations);
    }

    /** The game ends with the last life, once the explosion of the ship has been seen. */
    private boolean isOver() {
        return lives == 0 && ship.state() != Ship.State.EXPLODING;
    }

    /**
     * What the player does becomes what the ship and the bullets want; they get there at their own
     * pace. The bullets always go forwards, along the line that joins them with the mouse.
     */
    private void steer() {
        ship.thrust(thrusting());
        if (mouseKnown) {
            ship.aimAt(mouseColumn, mouseRow);
            for (Bullet bullet : ship.bullets) {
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
        for (Invader invader : invaders) {
            invader.paint();
        }
        for (Bullet bullet : ship.bullets) {
            bullet.paint();
        }
        ship.paint();
        scoreboard.paint(points, lives, ship.ammo());
    }
}
