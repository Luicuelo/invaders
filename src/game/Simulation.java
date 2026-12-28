 package game;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import javafx.scene.input.KeyCode;

import game.Models.Bullet;
import game.Models.Invader;
import game.Models.InvaderBullet;
import game.Models.Ship;

/**
 * The rules of the game, to be replaced when building another one: a ship hunts rows of invaders,
 * five of each class, a class to a row, one row below another, and they all march together along
 * their path. What the player does becomes what the ship and its bullets want, and here it is
 * decided what happens when things touch, with the score and the lives. How each thing looks,
 * moves and sounds is in its own class: {@link Ship}, {@link Invader} and {@link InvaderBullet} with
 * their classes, and {@link Bullet}. W or UP thrusts, the mouse steers, and its button or SPACE fires.
 */
final class Simulation {
    private final Ship ship;
    /** Every invader, row after row, from the top one to the bottom one. */
    private final List<Invader> invaders;
    /** The bullets of all the invaders. They are kept here to fly on when their invader is gone. */
    private final List<InvaderBullet> invaderBullets = new ArrayList<>();
    private final Scoreboard scoreboard;
    private int score;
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
        Models models = new Models(cells, sound);
        ship = models.ship();
        invaders = models.invaders(ship);
        for (Invader invader : invaders) {
            invaderBullets.addAll(invader.bullets);
        }
        // The ship runs into an invader: both explode, and it costs a life.
        ship.onCollision(invaders, hit -> {
            if (ship.state() == Ship.State.EXPLODING) {
                return;    // it touched two at once: only one life
            }
            lives--;
            ship.setState(Ship.State.EXPLODING);
            ((Invader) hit).setState(Invader.State.EXPLODING);
        });
        // The bullet of an invader reaches the ship: the ship explodes, and it costs a life.
        ship.onCollision(invaderBullets, hit -> {
            if (ship.state() == Ship.State.EXPLODING) {
                return;    // something else hit it at once: only one life
            }
            lives--;
            ship.setState(Ship.State.EXPLODING);
            ((InvaderBullet) hit).setState(InvaderBullet.State.READY);
        });
        // A bullet reaches an invader: both disappear, and the score goes up.
        for (Invader invader : invaders) {
            invader.onCollision(ship.bullets, hit -> {
                score += invader.score;
                ((Bullet) hit).setState(Bullet.State.RELOADING);
                invader.setState(Invader.State.EXPLODING);
            });
        }
    }

    void step(long iterations) {
        if (isOver()) {
            sound.stopAll();
            return;
        }
        steer();
        // Each one moves after those it looks for: the invaders look for bullets, and the ship for
        // the invaders and their bullets. So it finds them where they are going to be painted.
        for (Bullet bullet : ship.bullets) {
            bullet.step(iterations);
        }
        for (InvaderBullet bullet : invaderBullets) {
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
     * pace. All of them follow the mouse, but the bullets turn so little that they nearly always
     * leave the world before they can turn back.
     */
    private void steer() {
        ship.thrust(thrusting());
        if (mouseKnown) {
            ship.pilot.aimAt(mouseColumn, mouseRow);
            for (Bullet bullet : ship.bullets) {
                bullet.pilot.aimAt(mouseColumn, mouseRow);
            }
        }
    }

    /** While the player fires, a bullet leaves towards the mouse each time the ship can. */
    private void fire(long iterations) {
        if (firing() && ship.canFire(iterations)) {
            Bullet bullet = ship.fire(iterations);
            if (mouseKnown) {
                bullet.pilot.aimAt(mouseColumn, mouseRow);
                bullet.pilot.turnAtOnce();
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
        for (InvaderBullet bullet : invaderBullets) {
            bullet.paint();
        }
        ship.paint();
        scoreboard.paint(score, lives, ship.ammo());
    }
}
