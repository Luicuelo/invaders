package game;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import game.Sound.Instrument;
import game.Sound.Note;
import game.Sound.Tune;

/**
 * A model of the world: n sprites, each at a position relative to the model's anchor, and one
 * direction shared by all of them. The sprites are fixed pictures that several models can share;
 * everything that changes is kept here: the anchor, the direction, the speed, and which frame each
 * sprite shows.
 *
 * <p>The relative positions are given for a model facing north; turning the model turns the
 * bitmap and the relative position of every sprite. The turned positions of the eight directions
 * are worked out once, when the model is built, so painting never repeats the trigonometry.
 *
 * <p>The things of the game are at the end of the file: {@link Ship}, {@link Invader} and
 * {@link Bullet}. Each one extends this class and names its sprites with an enum of its own, in
 * the order in which it gives them to the constructor. The methods about one sprite take a value of
 * that enum.
 */
class Model {
    /**
     * Cells of a bitmap per cell of a drawing: one leaves every sprite at the size of its own
     * text drawing, two doubles them all, each in proportion to its drawing.
     */
    static final int SCALE = 2;

    /** The world where the model lives: it moves over it, collides in it and is painted on it. */
    final CellGrid cells;
    private final Sprite[] sprites;
    /** Position of each sprite relative to the anchor, per direction: [direction][sprite]{x, y}. */
    private final int[][][] positions;
    /** Whether each sprite is painted. */
    private final boolean[] shown;
    /** Whether each sprite collides, while it is shown. */
    private final boolean[] solid;
    /** Current frame of the animation of each sprite. */
    private final int[] currentFrames;
    /** Whether the animation of each sprite is played only once, instead of over and over. */
    private final boolean[] once;
    /** Anchor of the model in the grid. It can lie between two cells: it is painted in the nearest. */
    private double column;
    private double row;
    /** Whether the last move took the anchor past an edge of the world. */
    private boolean crossedEdge;
    /** Where the model goes, in degrees clockwise from north. */
    private double heading;
    /** Heading the model wants to have; {@link #step} takes it there. */
    private double targetHeading;
    /** The one of the eight directions closest to the heading: it chooses the bitmaps. */
    private Direction direction = Direction.N;
    /** Degrees of one turn: 45 for a model that only moves in the eight directions. */
    private double degreesPerTurn = 45;
    /** Ticks between one move and the next at the normal speed, the slowest one. */
    private final int baseTicksPerMove;
    /** The same at the current speed: the fewer, the faster, down to 1. */
    private int ticksPerMove;
    /** Ticks between moves that the model wants to reach; {@link #step} takes it there. */
    private int targetTicksPerMove;
    /** Whether the speed may change at the next move. */
    private boolean speedChangeDue;
    /** Ticks between one turn, or change of speed, and the next: the higher, the heavier it feels. */
    private final int inertia;
    /** Cells the anchor advances in one move. */
    private int cellsPerMove;
    /** What to do when it touches other models: one rule for each call to {@link #onCollision}. */
    private final List<CollisionRule> collisionRules = new ArrayList<>();

    /** Which models to look for, and what to do with each one that is touched. */
    private record CollisionRule(List<? extends Model> others, Consumer<Model> action) { }

    /**
     * @param cells        the world where it lives
     * @param sprites      sprites of the model
     * @param positions    one relative position {@code {x, y}} per sprite, facing north
     * @param ticksPerMove ticks between one move and the next at the normal speed
     * @param cellsPerMove cells it advances in one move
     * @param inertia      ticks between one turn, or change of speed, and the next
     */
    Model(CellGrid cells, Sprite[] sprites, int[][] positions, int ticksPerMove, int cellsPerMove,
            int inertia) {
        if (sprites.length != positions.length) {
            throw new IllegalArgumentException("There must be one position per sprite");
        }
        this.cells = cells;
        this.sprites = sprites;
        this.positions = turnedPositions(positions);
        shown = new boolean[sprites.length];
        Arrays.fill(shown, true);
        solid = new boolean[sprites.length];
        Arrays.fill(solid, true);
        currentFrames = new int[sprites.length];
        once = new boolean[sprites.length];
        baseTicksPerMove = ticksPerMove;
        this.ticksPerMove = ticksPerMove;
        targetTicksPerMove = ticksPerMove;
        this.cellsPerMove = cellsPerMove;
        this.inertia = inertia;
    }

    /** The relative positions turned to each of the eight directions, north first. */
    private static int[][][] turnedPositions(int[][] north) {
        Direction[] directions = Direction.values();
        int[][][] turned = new int[directions.length][north.length][2];
        for (int d = 0; d < directions.length; d++) {
            double radians = Math.toRadians(d * 360.0 / directions.length);
            double cos = Math.cos(radians);
            double sin = Math.sin(radians);
            for (int i = 0; i < north.length; i++) {
                turned[d][i][0] = (int) Math.round(north[i][0] * cos - north[i][1] * sin);
                turned[d][i][1] = (int) Math.round(north[i][0] * sin + north[i][1] * cos);
            }
        }
        return turned;
    }

    /** Moves the anchor of the model to the given cell. */
    void place(int column, int row) {
        this.column = column;
        this.row = row;
    }

    /** Changes the degrees of each turn: with few, the model draws wide curves. */
    void setDegreesPerTurn(double degrees) {
        degreesPerTurn = degrees;
    }

    /** Changes the cells it advances in one move. With zero it stands still, but its frames go on. */
    void setCellsPerMove(int distance) {
        cellsPerMove = distance;
    }

    /** Sets the speed the model wants to reach: the fewer ticks between moves, the faster. */
    void setTargetTicksPerMove(int ticks) {
        targetTicksPerMove = ticks;
    }

    /**
     * One tick of the model: it turns, moves, changes frame and changes speed, each thing when it
     * is time for it. At the end it looks for collisions, even if it has not moved: the others may
     * have come to it.
     *
     * <p>The speed only changes at a move. When the model slows down its lead loses one cell, and
     * the one that the anchor advances makes up for it: the picture never goes backwards.
     *
     * @param iterations ticks taken so far
     * @return whether the model has moved
     */
    boolean step(long iterations) {
        if (iterations % inertia == 0) {
            turn();
            speedChangeDue = true;
        }
        boolean moves = iterations % ticksPerMove == 0;
        if (moves) {
            move();
            animate();
            if (speedChangeDue) {
                ticksPerMove += Integer.signum(targetTicksPerMove - ticksPerMove);
                speedChangeDue = false;
            }
        }
        checkCollisions();
        return moves;
    }

    /**
     * Moves the anchor along the heading, over the closed world: past one edge it comes back in on
     * the opposite one. The longer of its two axes advances {@code cellsPerMove}, so on a diagonal
     * both do.
     */
    private void move() {
        double dx = Math.sin(Math.toRadians(heading));
        double dy = -Math.cos(Math.toRadians(heading));
        double longer = Math.max(Math.abs(dx), Math.abs(dy));
        double nextColumn = column + thousandths(dx / longer) * cellsPerMove;
        double nextRow = row + thousandths(dy / longer) * cellsPerMove;
        column = wrap(nextColumn, cells.columns());
        row = wrap(nextRow, cells.rows());
        crossedEdge = column != nextColumn || row != nextRow;
    }

    /** Rounds to thousandths, so that the eight directions advance whole cells. */
    private static double thousandths(double value) {
        return Math.round(value * 1000) / 1000.0;
    }

    private static double wrap(double position, int size) {
        if (position < 0) {
            return position + size;
        }
        return position < size ? position : position - size;
    }

    boolean hasCrossedEdge() {
        return crossedEdge;
    }

    /** Turns the model at once, so every sprite takes the bitmap and offset of the new direction. */
    void face(Direction direction) {
        setHeading(degreesOf(direction));
        targetHeading = heading;
    }

    /** Turns the model at once along the line that joins it with a cell; see {@link #aimAlong}. */
    void faceAlong(int x, int y) {
        aimAlong(x, y);
        setHeading(targetHeading);
    }

    private void setHeading(double degrees) {
        heading = degrees;
        direction = closestDirection(degrees);
    }

    private static double degreesOf(Direction direction) {
        return direction.ordinal() * 45;
    }

    private static Direction closestDirection(double degrees) {
        Direction[] directions = Direction.values();
        return directions[Math.floorMod((int) Math.round(degrees / 45), directions.length)];
    }

    /** The direction the model faces now. */
    Direction direction() {
        return direction;
    }

    /**
     * Angle of the line from the anchor to a cell, in degrees clockwise from north. The anchor
     * itself fits every angle equally, so it keeps the current one.
     */
    private double degreesTowards(int x, int y) {
        double dx = x - column;
        double dy = y - row;
        return dx == 0 && dy == 0 ? heading : Math.toDegrees(Math.atan2(dx, -dy));
    }

    /** Degrees from one heading to another the short way round: from -180 to 180. */
    private static double shortTurn(double from, double to) {
        double degrees = (to - from) % 360;
        if (degrees > 180) {
            return degrees - 360;
        }
        return degrees <= -180 ? degrees + 360 : degrees;
    }

    /** Cells from the anchor to the given cell, in a straight line. */
    double distanceTo(int x, int y) {
        return Math.hypot(x - column, y - row);
    }

    /**
     * Sets the direction the model wants to face: of the eight, the closest to the
     * given cell. When the cell is under the model it goes straight on; otherwise it would turn for
     * ever about it.
     */
    void aimAt(int x, int y) {
        targetHeading = distanceTo(x, y) > radius()
                ? degreesOf(closestDirection(degreesTowards(x, y))) : heading;
    }

    /**
     * Sets the heading the model wants to have: along the line that joins it with a cell. The line
     * has two ends, and the model goes to the one it has in front, so it never turns back:
     * once it has passed the cell, it goes away from it.
     */
    void aimAlong(int x, int y) {
        if (distanceTo(x, y) <= radius()) {
            return;    // too close to tell where the line goes
        }
        double towards = degreesTowards(x, y);
        boolean behind = Math.abs(shortTurn(heading, towards)) > 90;
        targetHeading = behind ? towards + 180 : towards;
    }

    /** Half the width of the main sprite: closer than this, a cell is under the model. */
    int radius() {
        return sprites[0].getWidth(0) / 2;
    }

    /** Turns towards the heading it wants to have, the short way round and one turn at most. */
    private void turn() {
        double degrees = shortTurn(heading, targetHeading);
        setHeading(heading + Math.max(-degreesPerTurn, Math.min(degreesPerTurn, degrees)));
    }

    /** Shows or hides one sprite of the model. Its animation goes over and over. */
    void show(Enum<?> part, boolean shown) {
        this.shown[part.ordinal()] = shown;
        once[part.ordinal()] = false;
    }

    /** Shows one sprite from its first frame to its last one, and then hides it. */
    void playOnce(Enum<?> part) {
        shown[part.ordinal()] = true;
        once[part.ordinal()] = true;
        currentFrames[part.ordinal()] = 0;
    }

    boolean isShown(Enum<?> part) {
        return shown[part.ordinal()];
    }

    /** Makes one sprite of the model collide or not. All of them do unless told otherwise. */
    void setSolid(Enum<?> part, boolean solid) {
        this.solid[part.ordinal()] = solid;
    }

    /**
     * Moves every sprite to its next frame. After the last one it goes back to the first, or
     * hides if it is played only once.
     */
    private void animate() {
        for (int i = 0; i < sprites.length; i++) {
            currentFrames[i]++;
            if (currentFrames[i] == sprites[i].frameCount()) {
                currentFrames[i] = 0;
                if (once[i]) {
                    shown[i] = false;
                }
            }
        }
    }

    /**
     * Cells the model is painted ahead of its anchor, to give a feeling of speed: 1 at the normal
     * speed, and one more for each tick that its moves have come closer.
     */
    private int lead() {
        return baseTicksPerMove + 1 - ticksPerMove;
    }

    /** Column where the model is seen: its anchor plus the lead. */
    int paintedColumn() {
        return columnAhead(0);
    }

    /** Row where the model is seen: its anchor plus the lead. */
    int paintedRow() {
        return rowAhead(0);
    }

    /** Column of the point some cells in front of the place where the model is seen. */
    int columnAhead(int distance) {
        return (int) Math.round(column) + along(direction.dx(), lead() + distance);
    }

    /** Row of the point some cells in front of the place where the model is seen. */
    int rowAhead(int distance) {
        return (int) Math.round(row) + along(direction.dy(), lead() + distance);
    }

    /**
     * The part of a distance that goes along one axis: all of it when facing straight, and the
     * distance by the cosine of 45 degrees on a diagonal, where both axes share it.
     *
     * @param axis how much the direction moves along the axis: -1, 0 or 1
     */
    private int along(int axis, int distance) {
        return (int) Math.round(axis * distance / Math.hypot(direction.dx(), direction.dy()));
    }

    /**
     * Paints the model: every shown sprite in its current frame and the model's direction,
     * centred on its relative position turned with the model. The anchor is taken where the lead
     * puts it. Painting changes nothing in the model.
     */
    void paint() {
        for (int i = 0; i < sprites.length; i++) {
            if (!shown[i]) {
                continue;
            }
            cells.stamp(sprites[i], bitmap(i), left(i), top(i),
                    sprites[i].colorOf(currentFrames[i]), CellGrid.MAX_INTENSITY);
        }
    }

    /** Bitmap that one sprite shows now. */
    private int bitmap(int sprite) {
        return sprites[sprite].bitmapOf(direction, currentFrames[sprite]);
    }

    /** Column where the bitmap of one sprite starts, so that its centre falls in its place. */
    private int left(int sprite) {
        return paintedColumn() + positions[direction.ordinal()][sprite][0] - width(sprite) / 2;
    }

    /** Row where the bitmap of one sprite starts, so that its centre falls in its place. */
    private int top(int sprite) {
        return paintedRow() + positions[direction.ordinal()][sprite][1] - height(sprite) / 2;
    }

    private int width(int sprite) {
        return sprites[sprite].getWidth(bitmap(sprite));
    }

    private int height(int sprite) {
        return sprites[sprite].getHeight(bitmap(sprite));
    }

    /**
     * From now on, at the end of every step, the model looks whether it touches any of the others,
     * and does something with each one that it touches. Each call adds a rule to the ones it had.
     *
     * @param action what to do; it receives the model that has been touched
     */
    void onCollision(List<? extends Model> others, Consumer<Model> action) {
        collisionRules.add(new CollisionRule(others, action));
    }

    private void checkCollisions() {
        for (CollisionRule rule : collisionRules) {
            for (Model other : collisions(rule.others())) {
                rule.action().accept(other);
            }
        }
    }

    /**
     * The models of the list that this one touches now, itself apart. The rectangles go first:
     * they are quick to compare and leave very few models to look at cell by cell.
     */
    List<Model> collisions(List<? extends Model> models) {
        List<Model> touched = new ArrayList<>();
        for (Model other : models) {
            if (other != this && isNear(other) && touches(other)) {
                touched.add(other);
            }
        }
        return touched;
    }

    /** Whether the rectangle of a sprite of this model overlaps that of one of the other. */
    boolean isNear(Model other) {
        for (int i = 0; i < sprites.length; i++) {
            for (int j = 0; j < other.sprites.length; j++) {
                if (collides(i) && other.collides(j) && spritesNear(i, other, j)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether this model and the other paint the same cell. */
    boolean touches(Model other) {
        for (int i = 0; i < sprites.length; i++) {
            for (int j = 0; j < other.sprites.length; j++) {
                if (collides(i) && other.collides(j) && spritesTouch(i, other, j)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** A hidden sprite never collides. */
    private boolean collides(int sprite) {
        return shown[sprite] && solid[sprite];
    }

    private boolean spritesNear(int mine, Model other, int theirs) {
        int dx = shortWay(left(mine), other.left(theirs), cells.columns());
        int dy = shortWay(top(mine), other.top(theirs), cells.rows());
        return dx < width(mine) && dx + other.width(theirs) > 0
                && dy < height(mine) && dy + other.height(theirs) > 0;
    }

    /** Looks only at the cells that both rectangles share, counted from the corner of mine. */
    private boolean spritesTouch(int mine, Model other, int theirs) {
        int dx = shortWay(left(mine), other.left(theirs), cells.columns());
        int dy = shortWay(top(mine), other.top(theirs), cells.rows());
        int right = Math.min(width(mine), dx + other.width(theirs));
        int bottom = Math.min(height(mine), dy + other.height(theirs));
        for (int y = Math.max(0, dy); y < bottom; y++) {
            for (int x = Math.max(0, dx); x < right; x++) {
                if (sprites[mine].getIntensity(bitmap(mine), x, y) > 0
                        && other.sprites[theirs].getIntensity(other.bitmap(theirs), x - dx, y - dy) > 0) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Cells from one position to another by the shorter way round the closed world: negative to
     * the left or up. Two models on opposite edges are close to each other.
     */
    private static int shortWay(int from, int to, int size) {
        return Math.floorMod(to - from + size / 2, size) - size / 2;
    }

    /**
     * The ship of the player: a hull and, while it thrusts, the flame behind it. It carries a few
     * bullets, and gets back the ones it fires little by little.
     */
    static final class Ship extends Model {
        /** The sprites of the ship, in the order the constructor gives them. */
        private enum Part { HULL, FLAME }

        /** Ticks between one move and the next with the thruster off. */
        private static final int TICKS_PER_MOVE = 5;
        /** Bullets it can carry. */
        private static final int MAX_AMMO = 5;

        /** Bullets left to fire. */
        private int ammo = MAX_AMMO;
        /** First tick when it can fire again. */
        private long nextShotTick;
        private final Sound sound;

        Ship(CellGrid cells, Sound sound) {
            super(cells, new Sprite[] {SpriteBuilder.hull(SCALE), SpriteBuilder.flame(SCALE)},
                    new int[][] {{0, 0}, {0, 13 * SCALE}},    // the flame hangs one hull below
                    TICKS_PER_MOVE, 1,
                    6);    // inertia: with more ticks between turns, it feels heavier
            this.sound = sound;
            setSolid(Part.FLAME, false);
            face(Direction.E);
        }

        @Override
        boolean step(long iterations) {
            if (iterations % 60 == 0) {    // one bullet back every second
                ammo = Math.min(MAX_AMMO, ammo + 1);
            }
            playEngine();
            return super.step(iterations);
        }

        /** Whether it has bullets and enough time has passed since the last shot. */
        boolean canFire(long iterations) {
            return ammo > 0 && iterations >= nextShotTick;
        }

        /** Spends a bullet, which leaves from the nose. */
        Bullet fire(long iterations) {
            ammo--;
            nextShotTick = iterations + 10;    // at most six a second
            Bullet.playShot(sound);
            return new Bullet(this);
        }

        int ammo() {
            return ammo;
        }

        /** Turns the thruster on or off: the ship shows its flame and speeds up little by little. */
        void thrust(boolean on) {
            show(Part.FLAME, on);
            setTargetTicksPerMove(on ? 1 : TICKS_PER_MOVE);
        }

        /**
         * The hiss of the thruster while the flame is seen. It is called on every tick, so
         * releasing the key, a pause or a reset put it right without extra events.
         */
        private void playEngine() {
            if (isShown(Part.FLAME)) {
                sound.start(Instrument.ENGINE, 1500);
            } else {
                sound.stop(Instrument.ENGINE);
            }
        }

        /** It has run into something: a low noise that dies away. */
        void explode() {
            sound.play(Instrument.EXPLOSION, 600, 750);
        }
    }

    /** An invader: it walks to the right and, when it is hit, it implodes. */
    static final class Invader extends Model {
        /**
         * The march, one note per step, common to all the invaders. The notes are those of the 1978
         * arcade machine, which was a little out of tune, put in tune and one octave lower. Each one
         * lasts 67 ms, four frames of that machine.
         */
        static final Tune MARCH = new Tune(Instrument.MARCH, 67,
                Note.D.hz(1), Note.C.hz(1), Note.B.hz(0), Note.A_SHARP.hz(0));
        /** The sound of the implosion, one falling note per frame. */
        private static final Tune BLOP = new Tune(Instrument.BLOP, 80,
                Note.C.hz(5), Note.G.hz(4), Note.C.hz(4));

        /** The sprites of the invader, in the order the constructor gives them. */
        private enum Part { BODY, IMPLOSION }

        private static final int CELLS_PER_MOVE = 4 * SCALE;

        /** Ticks since it was hit: the frames of the implosion follow them, so all last the same. */
        private long implosionTicks;
        /** The ship, to start again far from it. */
        private final Ship ship;
        private final Sound sound;

        /**
         * @param kind which invader, from the top row of the formation to the bottom one; see
         *             {@link Drawings#INVADERS}
         * @param ship the ship that hunts it
         */
        Invader(CellGrid cells, int kind, Ship ship, Sound sound) {
            super(cells, new Sprite[] {SpriteBuilder.invader(kind, SCALE), SpriteBuilder.implosion(SCALE)},
                    new int[][] {{0, 0}, {0, 0}},
                    10, CELLS_PER_MOVE,    // one move every ten ticks
                    1);
            this.ship = ship;
            this.sound = sound;
            setSolid(Part.IMPLOSION, false);
            face(Direction.E);
        }

        /** Appears in a cell, whole and walking. */
        void start(int column, int row) {
            place(column, row);
            show(Part.BODY, true);
            show(Part.IMPLOSION, false);
            setCellsPerMove(CELLS_PER_MOVE);
        }

        /** Stops and, instead of its body, shows the implosion. */
        void implode() {
            implosionTicks = 0;
            setCellsPerMove(0);
            show(Part.BODY, false);
            playOnce(Part.IMPLOSION);
            BLOP.rewind();
            BLOP.playNext(sound);
        }

        /** Whether the implosion is still being seen. */
        boolean isImploding() {
            return isShown(Part.IMPLOSION);
        }

        /**
         * Every step sounds, walking or imploding. When the implosion has ended, the invader starts
         * again half a world away from the ship, so that they do not crash at once.
         */
        @Override
        boolean step(long iterations) {
            boolean wasImploding = isImploding();
            boolean moved = super.step(wasImploding ? ++implosionTicks : iterations);
            if (wasImploding && !isImploding()) {
                start((ship.paintedColumn() + cells.columns() / 2) % cells.columns(), paintedRow());
            } else if (moved) {
                (wasImploding ? BLOP : MARCH).playNext(sound);
            }
            return moved;
        }
    }

    /** A bullet of the ship: a stick that flies almost straight, faster than the ship. */
    static final class Bullet extends Model {
        /** All the bullets share the sprite, so firing does not build it again. */
        private static final Sprite STICK = SpriteBuilder.bullet(SCALE);

        /** A bullet that leaves forwards from the nose of a ship. */
        Bullet(Ship ship) {
            super(ship.cells, new Sprite[] {STICK},
                    new int[][] {{0, 0}},
                    1, 3,    // three cells on every tick
                    1);
            setDegreesPerTurn(2);    // few, so that it goes almost straight
            face(ship.direction());
            // It starts where the ship ends. Near an edge that may be past it, and so on the other
            // side of the world.
            int distance = ship.radius() + radius();
            place(Math.floorMod(ship.columnAhead(distance), cells.columns()),
                    Math.floorMod(ship.rowAhead(distance), cells.rows()));
        }

        /** The sound of the shot, with the values of the Asteroids arcade machine. */
        static void playShot(Sound sound) {
            sound.slide(Instrument.LASER, 820, 110, 280);
        }
    }
}
