package game;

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
 * their classes, and {@link Bullet}. W or UP thrusts, the mouse steers, and its button or SPACE fires. A and D,
 * or LEFT and RIGHT, turn the ship.
 */
final class Simulation {
    private final CellGrid cells;
    private final Background background;
    private final Entities entities;
    private final Ship ship;
    private final List<FuelTank> fuelTanks;
    /** Every invader, row after row, from the top one to the bottom one, also those that are gone. */
    private final List<Invader> invaders;
    private final Scoreboard scoreboard;
    private final GameOver gameOver;
    private int level;
    private LevelSign levelSign;
    private int score;
    private int lives = 3;
    private final Sound sound;
    private final Keyboard keyboard;
    private final Mouse mouse;

    Simulation(CellGrid cells, Sound sound, Keyboard keyboard, Mouse mouse) {
        this.cells = cells;
        this.sound = sound;
        this.keyboard = keyboard;
        this.mouse = mouse;
        sound.stopAll();
        scoreboard = new Scoreboard(cells);
        entities = new Entities(cells, sound);
        ship = entities.ship();
        background = new Background(cells, ship);
        fuelTanks = entities.fuelTanks();
        invaders = entities.invaders(ship);
        // The bullets fly on when their invader is gone, so each invader gives the ones it fires.
        List<InvaderBullet> invaderBullets = invaders.stream()
                .flatMap(invader -> invader.bullets.stream()).toList();
        List<InvaderBullet> mines = invaders.stream()
                .flatMap(invader -> invader.getMines().stream()).toList();
        List<Shield> shields = invaders.stream().map(invader -> invader.shield).toList();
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
        if (isOver()) {
            ship.setState(Ship.State.GONE);    // that was its last explosion
            return;
        }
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
        turnWithKeys(iterations);
        if (mouse.isKnown()) {
            ship.aimAt(mouse.column(), mouse.row());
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

    /**
     * Where the mouse has to be for the ship to look straight ahead: just past the edge of the world.
     *
     * @return the column and the row, in that order
     */
    int[] ahead() {
        Direction ahead = ship.direction();
        double column = ship.column();
        double row = ship.row();
        while (cells.hasCell((int) Math.round(column), (int) Math.round(row))) {
            column += ahead.dx();
            row += ahead.dy();
        }
        return new int[] {(int) Math.round(column), (int) Math.round(row)};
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
            if (mouse.isKnown()) {
                bullet.pilot.aimAt(mouse.column(), mouse.row());
                bullet.pilot.turnAtOnce();
            }
        }
    }

    private boolean thrusting() {
        return keyboard.isDown(Key.UP) || keyboard.isDown(Key.W);
    }

    private boolean firing() {
        return mouse.isDown() || keyboard.isDown(Key.SPACE);
    }

    /** Paints the whole picture into the grid: the entities and the scoreboard over the background, and the images on top. */
    void paint() {
        entities.paint();
        scoreboard.paint(score, lives, ship.ammo(), ship.fuelLeft());
        cells.paint();    // mixes the layers: all that has been stamped until now
        paintImages();
    }

    /** The place to stamp images, over the picture already mixed: they have colours of their own. This game has none. */
    private void paintImages() {
    }
}
