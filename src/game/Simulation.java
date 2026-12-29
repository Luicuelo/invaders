 package game;

import java.util.ArrayList;
import java.util.List;

import game.Entities.Bullet;
import game.Entities.FuelTank;
import game.Entities.GameOver;
import game.Entities.Invader;
import game.Entities.InvaderBullet;
import game.Entities.LevelSign;
import game.Entities.Shield;
import game.Entities.Ship;
import game.Entities.ShipShield;
import game.Keyboard.Key;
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
    private final Background background;
    private final Entities entities;
    private final Ship ship;
    private final List<FuelTank> fuelTanks;
    /** Every invader, row after row, from the top one to the bottom one, also those that are gone. */
    private final List<Invader> invaders;
    /** The bullets of all the invaders, which fly on when their invader is gone. */
    private final List<InvaderBullet> invaderBullets = new ArrayList<>();
    private final Scoreboard scoreboard;
    private final GameOver gameOver;
    private int level;
    private LevelSign levelSign;
    private int score;
    private int lives = 3;
    private final Sound sound;
    private final Keyboard keyboard;
    private int mouseColumn;
    private int mouseRow;
    private boolean mouseKnown;
    /** Whether a mouse button is held down right now. */
    private boolean mouseDown;
    /** Whether the keys steer the ship, instead of the mouse. */
    private boolean keyboardMode;

    Simulation(CellGrid cells, Sound sound, Keyboard keyboard) {
        this.cells = cells;
        this.sound = sound;
        this.keyboard = keyboard;
        sound.stopAll();
        scoreboard = new Scoreboard(cells);
        entities = new Entities(cells, sound);
        ship = entities.ship();
        background = new Background(cells, ship);
        fuelTanks = entities.fuelTanks();
        invaders = entities.invaders(ship);
        List<InvaderBullet> mines = new ArrayList<>();
        List<Shield> shields = new ArrayList<>();
        for (Invader invader : invaders) {
            invaderBullets.addAll(invader.bullets);
            mines.addAll(invader.getMines());
            shields.add(invader.shield);
        }
        gameOver = entities.gameOver();
        // The ship touches a fuel tank: it takes all the fuel, unless it needs none, and is shielded.
        ship.onCollision(fuelTanks, tank -> {
            if (!ship.hasFullTank()) {
                ship.refuel();
                ship.shield.setState(ShipShield.State.UP);
                tank.setState(FuelTank.State.EMPTY);
            }
        });
        // The ship runs into an invader: both explode, and it costs a life.
        ship.onCollision(invaders, invader -> {
            if (!ship.canBeHit()) {
                return;    // shielded, or it touched two at once: only one life
            }
            lives--;
            ship.setState(Ship.State.EXPLODING);
            invader.setState(Invader.State.EXPLODING);
        });
        // The bullet of an invader reaches the ship: the ship explodes, and it costs a life.
        ship.onCollision(invaderBullets, bullet -> {
            if (!ship.canBeHit()) {
                return;    // shielded, or something else hit it at once: only one life
            }
            lives--;
            ship.setState(Ship.State.EXPLODING);
            bullet.burst();
        });
        // The bullet of an invader reaches the shield of the ship: the shield stops it.
        ship.shield.onCollision(invaderBullets, bullet -> bullet.burst());
        // A bullet of the ship reaches a mine: the mine explodes. The other bullets cannot be shot.
        Entity.onCollision(mines, ship.bullets, (mine, bullet) -> {
            bullet.setState(Bullet.State.RELOADING);
            mine.burst();
        });
        // A bullet comes near a shield: its invader raises it, if it can.
        for (Invader invader : invaders) {
            invader.shield.onNear(ship.bullets, invader.spacing(), bullet -> invader.raiseShield(ship));
        }
        // A bullet reaches a shield: the shield stops it.
        Entity.onCollision(shields, ship.bullets, (shield, bullet) -> {
            if (!shield.isUp()) {
                return;    // it has already stopped one, and is only seen
            }
            bullet.setState(Bullet.State.RELOADING);
            shield.setState(Shield.State.HIT);
        });
        // A bullet reaches an invader: both disappear, and the score goes up.
        Entity.onCollision(invaders, ship.bullets, (invader, bullet) -> {
            addScore(invader.score);
            bullet.setState(Bullet.State.RELOADING);
            invader.setState(Invader.State.EXPLODING);
        });
        startNextLevel();
    }

    /** All the invaders again, each time with one more shield: two in the first level, five at most. */
    private void startNextLevel() {
        level++;
        levelSign = entities.levelSign(level);
        Invader.MARCH.rewind();
        ship.appear();
        entities.lineUp(invaders);
        for (Invader invader : invaders) {
            invader.setShieldCount(Math.min(level + 1, 5));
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
        for (FuelTank tank : fuelTanks) {
            tank.step(iterations);
        }
        // The ship goes before the invaders: they look for its bullets where they are going to be painted.
        ship.step(iterations);
        background.step();
        setInvadersSpeed();
        for (Invader invader : invaders) {
            invader.turnAtEdge();
        }
        boolean marched = false;
        for (Invader invader : invaders) {
            marched |= invader.step(iterations);
        }
        if (marched) {
            Invader.MARCH.playNext(sound);    // they move together, so the march sounds once
        }
        fire(iterations);
        if (invadersLeft() == 0 && lives > 0) {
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

    /** What the player does becomes what the ship and its bullets want; they get there at their own pace. */
    private void steer(long iterations) {
        ship.thrust(thrusting());
        if (keyboardMode) {
            turnWithKeys(iterations);
            putMouseAhead();
        }
        if (mouseKnown) {
            ship.aimAt(mouseColumn, mouseRow);
        }
    }

    /** D or RIGHT turns the ship to the right, and A or LEFT to the left. */
    private void turnWithKeys(long iterations) {
        if (keyboard.isDown(Key.D) || keyboard.isDown(Key.RIGHT)) {
            ship.turnTo(ship.direction().rotate(), iterations);
        } else if (keyboard.isDown(Key.A) || keyboard.isDown(Key.LEFT)) {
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

    /** Those that are not gone. */
    private int invadersLeft() {
        return (int) invaders.stream().filter(invader -> invader.state() != Invader.State.GONE).count();
    }

    /** The fewer they are, the faster they go: from ten ticks between moves with all of them to four. */
    private void setInvadersSpeed() {
        int ticks = 4 + (Invader.TICKS_PER_MOVE - 4) * invadersLeft() / invaders.size();    // a rule of three
        for (Invader invader : invaders) {
            invader.pilot.setTargetTicksPerMove(ticks);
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

    private boolean thrusting() {
        return keyboard.isDown(Key.UP) || keyboard.isDown(Key.W);
    }

    private boolean firing() {
        return mouseDown || keyboard.isDown(Key.SPACE);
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

    /** Stamps the entities, and the scoreboard on top, into the grid's layers, which paint then mixes. */
    void paint() {
        for (FuelTank tank : fuelTanks) {
            tank.paint();
        }
        for (Invader invader : invaders) {
            invader.paint();
        }
        for (InvaderBullet bullet : invaderBullets) {
            bullet.paint();    // here, and not in each invader, to be over all of them
        }
        if (!isOver()) {
            ship.paint();
        }
        scoreboard.paint(score, lives, ship.ammo(), ship.fuelLeft());
        levelSign.paint();
        gameOver.paint();
    }

    /** The place to stamp images, over the picture already painted. This game has none. */
    void paintImages() {
    }
}
