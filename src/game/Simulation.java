package game;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import javafx.scene.input.KeyCode;

import game.Sound.Instrument;
import game.Sound.Note;
import game.Sound.Tune;

/**
 * Replaceable example: a ship walks horizontally across the closed world and
 * shows its flame while a thrust key is held. The pictures are built at start
 * by {@link SpriteBuilder}; the {@link Model} of the ship holds them, knows
 * which bitmap and where each one goes, and here only the keys and the walk are
 * decided. Above it an invader walks to the right for ever, until a bullet or the
 * ship hits it: a bullet gives points and the ship loses a life. W or UP thrusts, the mouse steers
 * the ship and its bullets, and its button or SPACE fires.
 */
final class Simulation {
    /**
     * Cells of a bitmap per cell of a drawing: one leaves every sprite at the size of its own
     * text drawing, two doubles them all, each in proportion to its drawing.
     */
    private static final int SCALE = 2;
    /** Ticks between one move of the ship and the next with the thruster off. */
    private static final int TICKS_PER_MOVE = 5;
    /** The same with the thruster on, once it has reached its full speed. */
    private static final int TICKS_PER_MOVE_THRUSTING = 1;
    /** Ticks the ship takes to turn one eighth or to change speed: the higher, the heavier. */
    private static final int INERTIA = 6;
    /** Pitch of the hiss of the thruster: the higher, the sharper. */
    private static final double ENGINE_HZ = 1500;
    /** Index of the flame among the sprites of the ship model. */
    private static final int FLAME = 1;
    /**
     * Cells from the hull's anchor to the flame's anchor when facing north, in cells of
     * the hull's drawing: the flame hangs one hull below it.
     */
    private static final int FLAME_DISTANCE = 13;
    /** Kind of the invader on show: the horned one. */
    private static final int INVADER_KIND = 0;
    /** Ticks between one move of the invader and the next. */
    private static final int INVADER_TICKS_PER_MOVE = 10;
    /** Cells the invader advances in one move. */
    private static final int INVADER_CELLS_PER_MOVE = 4 * SCALE;
    /** Length of each note of the march: four frames of the arcade machine. */
    private static final int MARCH_NOTE_MS = 67;
    /** Index of the sprite of the invader itself. */
    private static final int BODY = 0;
    /** Index of the sprite seen when the invader is hit. */
    private static final int IMPLOSION = 1;
    /** Length of each note of the implosion. */
    private static final int BLOP_NOTE_MS = 80;
    /** Cells the bullet advances on every tick: faster than the ship at its full speed. */
    private static final int BULLET_CELLS_PER_MOVE = 3;
    /** Degrees the bullet can turn on every tick: the fewer, the straighter it goes. */
    private static final int BULLET_DEGREES_PER_TURN = 2;
    /** The shot: a note that falls quickly, with the values of the Asteroids arcade machine. */
    private static final double SHOT_FROM_HZ = 820;
    private static final double SHOT_TO_HZ = 110;
    private static final int SHOT_MS = 280;
    /** Ticks between two shots when the button is held down. */
    private static final int TICKS_PER_SHOT = 10;
    /** Bullets the ship can carry, and ticks it takes to get one back. */
    private static final int MAX_AMMO = 5;
    private static final int TICKS_PER_RELOAD = 60;
    private static final int LIVES = 3;
    private static final int POINTS_PER_INVADER = 10;
    /** The explosion of the ship: a low noise that dies away. */
    private static final double EXPLOSION_HZ = 600;
    private static final int EXPLOSION_MS = 750;

    private final Sprite hull;
    private final Sprite flame;
    private final Model ship;
    private final Model invader;
    private final Sprite bulletSprite;
    /** The bullets in flight. */
    private final List<Model> bullets = new ArrayList<>();
    private final Scoreboard scoreboard = new Scoreboard();
    private int points;
    private int lives;
    /** Bullets left to fire. */
    private int ammo;
    /** First tick when the ship can fire again. */
    private long nextShotTick;
    /** Tick when the invader was hit: the frames of the implosion count from it. */
    private long crashTick;
    private final Sound sound;
    private final Set<KeyCode> keys = EnumSet.noneOf(KeyCode.class);
    /**
     * The march of the invaders, one note per step. The notes are those of the 1978 arcade
     * machine, which was a little out of tune, put in tune and one octave lower.
     */
    private final Tune march = new Tune(Instrument.MARCH, MARCH_NOTE_MS,
            Note.D.hz(1), Note.C.hz(1), Note.B.hz(0), Note.A_SHARP.hz(0));
    /** The sound of the implosion, one falling note per frame. */
    private final Tune blop = new Tune(Instrument.BLOP, BLOP_NOTE_MS,
            Note.C.hz(5), Note.G.hz(4), Note.C.hz(4));
    private int mouseColumn;
    private int mouseRow;
    private boolean mouseKnown;
    /** Whether a mouse button is held down right now. */
    private boolean mouseDown;

    Simulation(Sound sound) {
        this.sound = sound;
        hull = SpriteBuilder.hull(SCALE);
        flame = SpriteBuilder.flame(SCALE);
        ship = new Model(
                new Sprite[] {hull, flame},
                new int[][] {{0, 0}, {0, FLAME_DISTANCE * SCALE}},
                TICKS_PER_MOVE, 1, INERTIA);
        ship.face(Direction.E);
        ship.setSolid(FLAME, false);
        invader = new Model(
                new Sprite[] {
                    SpriteBuilder.invader(INVADER_KIND, SCALE), SpriteBuilder.implosion(SCALE)},
                new int[][] {{0, 0}, {0, 0}},
                INVADER_TICKS_PER_MOVE, INVADER_CELLS_PER_MOVE, 1);
        invader.face(Direction.E);
        invader.setSolid(IMPLOSION, false);
        bulletSprite = SpriteBuilder.bullet(SCALE);
    }

    void initialize(CellGrid cells) {
        cells.fill(Palette.BACKGROUND.getIndex());
        sound.stopAll();
        ship.place(0, cells.rows() / 2);
        placeInvader(cells, 0);
        bullets.clear();
        points = 0;
        lives = LIVES;
        ammo = MAX_AMMO;
        nextShotTick = 0;
    }

    /** Puts the invader in a column, whole and walking. */
    private void placeInvader(CellGrid cells, int column) {
        invader.place(column, cells.rows() / 6);
        invader.show(BODY, true);
        invader.show(IMPLOSION, false);
        invader.setCellsPerMove(INVADER_CELLS_PER_MOVE);
    }

    void step(CellGrid cells, long iterations) {
        if (isOver()) {
            sound.stopAll();
            return;
        }
        stepShip(cells, iterations);
        stepBullets(cells, iterations);
        stepGun(cells, iterations);
        if (invader.isShown(IMPLOSION)) {
            stepImplosion(cells, iterations);
        } else {
            stepInvader(cells, iterations);
            checkHits(cells, iterations);
        }
    }

    /** The game ends with the last life, once the implosion has been seen. */
    private boolean isOver() {
        return lives == 0 && !invader.isShown(IMPLOSION);
    }

    /** A bullet destroys the invader and gives points; the ship does it too, but loses a life. */
    private void checkHits(CellGrid cells, long iterations) {
        List<Model> hits = invader.collisions(bullets, cells);
        if (!hits.isEmpty()) {
            bullets.removeAll(hits);
            points += POINTS_PER_INVADER;
            startImplosion(iterations);
        } else if (ship.touches(invader, cells)) {
            lives--;
            sound.play(Instrument.EXPLOSION, EXPLOSION_HZ, EXPLOSION_MS);
            startImplosion(iterations);
        }
    }

    /** The invader stops and, instead of its body, it shows the implosion. */
    private void startImplosion(long iterations) {
        crashTick = iterations;
        invader.setCellsPerMove(0);
        invader.show(BODY, false);
        invader.playOnce(IMPLOSION);
        blop.rewind();
        blop.playNext(sound);
    }

    /**
     * One note per frame; when there are no more, the invader starts again half a world away from
     * the ship, so that they do not crash at once.
     */
    private void stepImplosion(CellGrid cells, long iterations) {
        if (!invader.step(cells, iterations - crashTick)) {
            return;
        }
        if (invader.isShown(IMPLOSION)) {
            blop.playNext(sound);
        } else {
            placeInvader(cells, (ship.paintedColumn() + cells.columns() / 2) % cells.columns());
        }
    }

    /** What the player does becomes what the ship wants; the ship gets there at its own pace. */
    private void stepShip(CellGrid cells, long iterations) {
        boolean thrusting = thrusting();
        ship.show(FLAME, thrusting);
        ship.setTargetTicksPerMove(thrusting ? TICKS_PER_MOVE_THRUSTING : TICKS_PER_MOVE);
        if (mouseKnown) {
            ship.aimAt(mouseColumn, mouseRow);
        }
        ship.step(cells, iterations);
        soundEngine(thrusting);
    }

    /**
     * Each bullet goes along the line that joins it with the mouse, always forwards, until it
     * leaves the world.
     */
    private void stepBullets(CellGrid cells, long iterations) {
        for (Model bullet : bullets) {
            if (mouseKnown) {
                bullet.aimAlong(mouseColumn, mouseRow);
            }
            bullet.step(cells, iterations);
        }
        bullets.removeIf(Model::hasCrossedEdge);
    }

    /** The gun gets its bullets back little by little, and fires while it has any. */
    private void stepGun(CellGrid cells, long iterations) {
        if (iterations % TICKS_PER_RELOAD == 0) {
            ammo = Math.min(MAX_AMMO, ammo + 1);
        }
        if (firing() && ammo > 0 && iterations >= nextShotTick) {
            ammo--;
            nextShotTick = iterations + TICKS_PER_SHOT;
            bullets.add(newBullet(cells));
            sound.slide(Instrument.LASER, SHOT_FROM_HZ, SHOT_TO_HZ, SHOT_MS);
        }
    }

    /** A bullet that leaves from the nose of the ship, forwards, along the line to the mouse. */
    private Model newBullet(CellGrid cells) {
        Model bullet = new Model(
                new Sprite[] {bulletSprite},
                new int[][] {{0, 0}},
                1, BULLET_CELLS_PER_MOVE, 1);
        bullet.setDegreesPerTurn(BULLET_DEGREES_PER_TURN);
        // Half a ship and half a bullet ahead, so that the bullet starts where the ship ends. Near an
        // edge that may be past it, and so on the other side of the world.
        int distance = (hull.getWidth(0) + bulletSprite.getWidth(0)) / 2;
        bullet.place(Math.floorMod(ship.columnAhead(distance), cells.columns()),
                Math.floorMod(ship.rowAhead(distance), cells.rows()));
        bullet.face(ship.direction());
        if (mouseKnown) {
            bullet.faceAlong(mouseColumn, mouseRow);
        }
        return bullet;
    }

    /**
     * The hiss is a state re-asserted every tick, so releasing the key, a pause or a reset
     * resynchronise it without extra events.
     */
    private void soundEngine(boolean thrusting) {
        if (thrusting) {
            sound.start(Instrument.ENGINE, ENGINE_HZ);
        } else {
            sound.stop(Instrument.ENGINE);
        }
    }

    /** Every time the invader moves, it sounds. */
    private void stepInvader(CellGrid cells, long iterations) {
        if (invader.step(cells, iterations)) {
            march.playNext(sound);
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
    void paint(CellGrid cells) {
        invader.paint(cells);
        for (Model bullet : bullets) {
            bullet.paint(cells);
        }
        ship.paint(cells);
        scoreboard.paint(cells, points, lives, ammo);
    }
}