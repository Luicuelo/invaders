 package game;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import javafx.scene.input.KeyCode;

import game.Models.Bullet;
import game.Models.FuelTank;
import game.Models.GameOver;
import game.Models.Invader;
import game.Models.InvaderBullet;
import game.Models.LevelSign;
import game.Models.Mine;
import game.Models.Shield;
import game.Models.Ship;
import game.Models.ShipShield;
import game.Sound.Instrument;
import game.Sound.Note;

/**
 * The rules of the game, to be replaced when building another one: a ship hunts rows of invaders,
 * six of each class, a class to a row, one row below another, and they all march together along
 * their path. When none is left, a harder level begins. What the player does becomes what the ship and its bullets want, and here it is
 * decided what happens when things touch, with the score and the lives. How each thing looks,
 * moves and sounds is in its own class: {@link Ship}, {@link Invader} and {@link InvaderBullet} with
 * their classes, and {@link Bullet}. W or UP thrusts, the mouse steers, and its button or SPACE fires. In the
 * keyboard mode A and D, or LEFT and RIGHT, steer instead of the mouse.
 */
final class Simulation {
    private final CellGrid cells;
    private final Models models;
    private final Ship ship;
    private final List<FuelTank> fuelTanks;
    /** Every invader, row after row, from the top one to the bottom one. */
    private final List<Invader> invaders = new ArrayList<>();
    /** How many there were at the start of the level. */
    private int invadersAtStart;
    /** The bullets of all the invaders. They are kept here to fly on when their invader is gone. */
    private final List<InvaderBullet> invaderBullets = new ArrayList<>();
    private final Scoreboard scoreboard;
    private final GameOver gameOver;
    private int level;
    private LevelSign levelSign;
    private int score;
    private int lives = 3;
    private final Sound sound;
    private final Set<KeyCode> keys = EnumSet.noneOf(KeyCode.class);
    private int mouseColumn;
    private int mouseRow;
    private boolean mouseKnown;
    /** Whether a mouse button is held down right now. */
    private boolean mouseDown;
    /** Whether the keys steer the ship, instead of the mouse. */
    private boolean keyboardMode;

    Simulation(CellGrid cells, Sound sound) {
        this.cells = cells;
        this.sound = sound;
        cells.fill(Palette.BACKGROUND.getIndex());
        sound.stopAll();
        scoreboard = new Scoreboard(cells);
        models = new Models(cells, sound);
        ship = models.ship();
        fuelTanks = models.fuelTanks();
        gameOver = models.gameOver();
        // The ship touches a fuel tank: it takes all the fuel, unless it needs none, and is shielded.
        ship.onCollision(fuelTanks, hit -> {
            if (!ship.hasFullTank()) {
                ship.refuel();
                ship.shield.setState(ShipShield.State.UP);
                ((FuelTank) hit).setState(FuelTank.State.EMPTY);
            }
        });
        // The ship runs into an invader: both explode, and it costs a life.
        ship.onCollision(invaders, hit -> {
            if (!ship.canBeHit()) {
                return;    // shielded, or it touched two at once: only one life
            }
            lives--;
            ship.setState(Ship.State.EXPLODING);
            ((Invader) hit).setState(Invader.State.EXPLODING);
        });
        // The bullet of an invader reaches the ship: the ship explodes, and it costs a life.
        ship.onCollision(invaderBullets, hit -> {
            if (!ship.canBeHit()) {
                return;    // shielded, or something else hit it at once: only one life
            }
            lives--;
            ship.setState(Ship.State.EXPLODING);
            ((InvaderBullet) hit).burst();
        });
        // The bullet of an invader reaches the shield of the ship: the shield stops it.
        ship.shield.onCollision(invaderBullets, hit -> ((InvaderBullet) hit).burst());
        startNextLevel();
    }

    /** All the invaders again, each time with one more shield: two in the first level, five at most. */
    private void startNextLevel() {
        level++;
        levelSign = models.levelSign(level);
        Invader.MARCH.rewind();
        ship.appear();
        models.addInvaders(invaders, ship, Math.min(level + 1, 5));
        invadersAtStart = invaders.size();
        invaderBullets.clear();
        for (Invader invader : invaders) {
            invaderBullets.addAll(invader.bullets);
        }
        // A bullet of the ship reaches a mine: the mine explodes. The other bullets cannot be shot.
        for (InvaderBullet bullet : invaderBullets) {
            if (bullet instanceof Mine mine) {
                mine.onCollision(ship.bullets, hit -> {
                    ((Bullet) hit).setState(Bullet.State.RELOADING);
                    mine.burst();
                });
            }
        }
        // A bullet reaches a shield: the shield stops it.
        for (Invader invader : invaders) {
            for (Shield shield : invader.shields) {
                shield.onCollision(ship.bullets, hit -> {
                    if (!shield.isUp()) {
                        return;    // it has already stopped one, and is only seen
                    }
                    ((Bullet) hit).setState(Bullet.State.RELOADING);
                    shield.setState(Shield.State.HIT);
                });
            }
        }
        // A bullet reaches an invader: both disappear, and the score goes up.
        for (Invader invader : invaders) {
            invader.onCollision(ship.bullets, hit -> {
                addScore(invader.score);
                ((Bullet) hit).setState(Bullet.State.RELOADING);
                invader.setState(Invader.State.EXPLODING);
            });
        }
    }

    void step(long iterations) {
        levelSign.step(iterations);
        gameOver.step(iterations);
        if (isOver()) {
            sound.stopAll();
            gameOver.show();
            return;
        }
        steer(iterations);
        // Each one moves after those it looks for: the invaders look for bullets, and the ship for
        // the invaders and their bullets. So it finds them where they are going to be painted.
        for (FuelTank tank : fuelTanks) {
            tank.step(iterations);
        }
        for (Bullet bullet : ship.bullets) {
            bullet.step(iterations);
        }
        for (InvaderBullet bullet : invaderBullets) {
            bullet.step(iterations);
        }
        raiseShields();
        setInvadersSpeed();
        for (Invader invader : invaders) {
            invader.turnAtEdge();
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
        if (invaders.isEmpty() && lives > 0) {
            startNextLevel();
        }
    }

    /** Every five hundred points there is one more life. */
    private void addScore(int points) {
        int livesWon = (score + points) / 500 - score / 500;
        score += points;
        if (livesWon > 0) {
            lives += livesWon;
            sound.slide(Instrument.BEEP, Note.C.hz(5), Note.C.hz(7), 400);    // a happy whistle
        }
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
    private void steer(long iterations) {
        ship.thrust(thrusting());
        if (keyboardMode) {
            turnWithKeys(iterations);
            putMouseAhead();
        }
        if (mouseKnown) {
            ship.pilot.aimAt(mouseColumn, mouseRow);
            for (Bullet bullet : ship.bullets) {
                bullet.pilot.aimAt(mouseColumn, mouseRow);
            }
        }
    }

    /** D or RIGHT turns the ship to the right, and A or LEFT to the left. */
    private void turnWithKeys(long iterations) {
        if (keys.contains(KeyCode.D) || keys.contains(KeyCode.RIGHT)) {
            ship.turnTo(ship.direction().rotate(), iterations);
        } else if (keys.contains(KeyCode.A) || keys.contains(KeyCode.LEFT)) {
            ship.turnTo(ship.direction().antiRotate(), iterations);
        }
    }

    /** As if the mouse was where the ship looks, just past the edge of the world. */
    private void putMouseAhead() {
        Direction ahead = ship.direction();
        double column = ship.column();
        double row = ship.row();
        while (cells.hasCell((int) Math.round(column), (int) Math.round(row))) {
            column += ahead.dx();
            row += ahead.dy();
        }
        mouseMoved((int) Math.round(column), (int) Math.round(row));
    }

    /** The fewer they are, the faster they go: from ten ticks between moves with all of them to four. */
    private void setInvadersSpeed() {
        int ticks = 4 + (Invader.TICKS_PER_MOVE - 4) * invaders.size() / invadersAtStart;    // a rule of three
        for (Invader invader : invaders) {
            invader.pilot.setTargetTicksPerMove(ticks);
        }
    }

    /** An invader with a bullet near raises a shield, if it can. */
    private void raiseShields() {
        for (Invader invader : invaders) {
            for (Bullet bullet : ship.bullets) {
                if (bullet.state() == Bullet.State.FLYING && invader.isNear(bullet)) {
                    invader.raiseShield(ship);
                }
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

    /** Chooses who steers the ship: the keys or the mouse. */
    void setKeyboardMode(boolean on) {
        keyboardMode = on;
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
        for (FuelTank tank : fuelTanks) {
            tank.paint();
        }
        for (Invader invader : invaders) {
            invader.paint();
        }
        for (Bullet bullet : ship.bullets) {
            bullet.paint();
        }
        for (InvaderBullet bullet : invaderBullets) {
            bullet.paint();
        }
        if (!isOver()) {
            ship.paint();
        }
        scoreboard.paint(score, lives, ship.ammo(), ship.fuelLeft());
        levelSign.paint();
        gameOver.paint();
    }
}
