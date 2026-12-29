package game;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A model of the world: some pieces, each one a sprite at a position relative to the model's
 * anchor, and one heading shared by all of them. The sprites are fixed pictures that several
 * models can share; everything that changes is kept here: the anchor, the heading and the speed,
 * and in each {@link Piece}, whether it is seen. The heading and the speed it wants to reach are in
 * its {@link ModelPilot}.
 *
 * <p>The things of the game are in {@link Models}. Each one extends this class, adds its pieces with
 * {@link #addPiece} and names them with an enum of its own. The methods about one piece take its
 * name.
 */
class Model {
    /**
     * A state of a model. Each model has an enum with its own.
     */
    interface State {
        /** Ticks it lasts, 0 for ever. */
        int duration();

        /** The state the model goes into when this one lasts out. */
        State nextState();
    }

    /** The world where the model lives: it moves over it, collides in it and is painted on it. */
    final CellGrid cells;
    /** What the model is made of, the main piece first. */
    private final List<Piece> pieces = new ArrayList<>();
    /** Anchor of the model in the grid. It can lie between two cells: it is painted in the nearest. */
    private double column;
    private double row;
    /** Whether the last move took the model to an edge of the world, any of the four. */
    private boolean crossedEdge;
    /**
     * Where the model goes, in degrees clockwise from north. It is painted facing the closest of
     * the eight directions; see {@link #direction}.
     */
    double heading;
    /** Ticks between one move and the next at the normal speed, the slowest one. */
    private final int baseTicksPerMove;
    /** The same at the current speed: the fewer, the faster, down to 1. */
    int ticksPerMove;
    /** Cells the anchor advances in one move. */
    private int cellsPerMove;
    /** Takes the heading and the speed, little by little, to the ones the model wants. */
    final ModelPilot pilot;
    /** What to do when it touches other models: one rule for each call to {@link #onCollision}. */
    private final List<CollisionRule> collisionRules = new ArrayList<>();

    /** Which models to look for, and what to do with each one that is touched. */
    private record CollisionRule(List<? extends Model> others, Consumer<Model> action) { }

    /** The state it is in now, and the iteration it went into it. */
    private State state;
    private long stateStart;
    /** The iteration of the last step: the time the states are measured by. */
    private long now;

    /**
     * @param cells          the world where it lives
     * @param ticksPerMove   ticks between one move and the next at the normal speed
     * @param cellsPerMove   cells it advances in one move
     * @param ticksPerTurn   ticks between one turn and the next: the higher, the heavier it feels
     * @param degreesPerTurn degrees it turns at most in one turn: the fewer, the wider its curves
     */
    Model(CellGrid cells, int ticksPerMove, int cellsPerMove, int ticksPerTurn, double degreesPerTurn) {
        this.cells = cells;
        baseTicksPerMove = ticksPerMove;
        this.ticksPerMove = ticksPerMove;
        this.cellsPerMove = cellsPerMove;
        pilot = new ModelPilot(this, ticksPerTurn, degreesPerTurn);
    }

    /** A model that turns from one of the eight directions to the next. */
    Model(CellGrid cells, int ticksPerMove, int cellsPerMove, int ticksPerTurn) {
        this(cells, ticksPerMove, cellsPerMove, ticksPerTurn, Direction.DEGREES_APART);
    }

    /** The same, and it can turn on every tick. */
    Model(CellGrid cells, int ticksPerMove, int cellsPerMove) {
        this(cells, ticksPerMove, cellsPerMove, 1);
    }

    /**
     * Changes the state of the model: it leaves the one it is in, enters the new one, and the
     * time of the new one starts at the iteration of the last step.
     */
    void setState(State next) {
        if (state == next) {
            return;
        }
        if (state != null) {
            exit(state);
        }
        state = next;
        stateStart = now;
        enter(next);
    }

    /** What the model does on entering a state: the parts it shows, its speed, its sounds. */
    void enter(State state) {
    }

    /** What the model does on leaving a state. */
    void exit(State state) {
    }

    /** The state the model is in now. */
    State state() {
        return state;
    }

    /** Ticks since the model went into its state. */
    long stateTicks() {
        return now - stateStart;
    }

    /**
     * Adds a piece to the model. The first one is the main one, which gives it its size.
     *
     * @param name       value of the enum of the model that names the piece
     * @param sprite     its picture
     * @param x          cells from the anchor to its centre, to the right, with the model facing north
     * @param y          the same, down
     * @param frameTicks ticks that each frame of its animation is seen
     */
    void addPiece(Enum<?> name, Sprite sprite, int x, int y, int frameTicks) {
        pieces.add(new Piece(name, sprite, x, y, frameTicks));
    }

    /** Adds a piece that is a still picture, with only one frame. */
    void addPiece(Enum<?> name, Sprite sprite, int x, int y) {
        addPiece(name, sprite, x, y, 1);
    }

    private Piece piece(Enum<?> name) {
        for (Piece piece : pieces) {
            if (piece.name == name) {
                return piece;
            }
        }
        throw new IllegalArgumentException("The model has no piece " + name);
    }

    /** Moves the anchor of the model to the given cell. */
    void place(int column, int row) {
        this.column = column;
        this.row = row;
    }

    /** Column of the anchor. */
    double column() {
        return column;
    }

    /** Row of the anchor. */
    double row() {
        return row;
    }

    /** Changes the cells it advances in one move. With zero it stands still, but its frames go on. */
    void setCellsPerMove(int distance) {
        cellsPerMove = distance;
    }

    /**
     * One tick of the model: it turns, moves and changes speed, each thing when it is time for
     * it. At the end it looks for collisions, even if it has not moved: the others may
     * have come to it.
     *
     * <p>At the start it checks the time of its state: if the state lasts and its ticks are over,
     * it goes into the next one. The {@link ModelPilot} turns it, and changes its speed at each move.
     * When the model slows down its lead loses one cell, and the one that the anchor advances
     * makes up for it: the picture never goes backwards.
     *
     * @param iterations ticks taken so far
     * @return whether the model has moved
     */
    boolean step(long iterations) {
        now = iterations;
        if (state != null && state.duration() > 0 && stateTicks() >= state.duration()) {
            setState(state.nextState());
        }
        pilot.turn(iterations);
        boolean moves = iterations % ticksPerMove == 0;
        if (moves) {
            move();
            pilot.changeSpeed();
        }
        checkCollisions();
        return moves;
    }

    /**
     * Moves the anchor along the heading. Past the right edge it comes back in on the left one, and
     * the other way round; at the top and the bottom it stops. The longer of its two axes
     * advances {@code cellsPerMove}, so on a diagonal both do.
     */
    private void move() {
        double dx = Math.sin(Math.toRadians(heading));
        double dy = -Math.cos(Math.toRadians(heading));
        double longer = Math.max(Math.abs(dx), Math.abs(dy));
        double nextColumn = column + thousandths(dx / longer) * cellsPerMove;
        double nextRow = row + thousandths(dy / longer) * cellsPerMove;
        column = wrapColumn(nextColumn);
        row = keepInside(nextRow);
        crossedEdge = column != nextColumn || row != nextRow;
    }

    /** Rounds to thousandths, so that the eight directions advance whole cells. */
    private static double thousandths(double value) {
        return Math.round(value * 1000) / 1000.0;
    }

    private double wrapColumn(double position) {
        if (position < 0) {
            return position + cells.columns();
        }
        return position < cells.columns() ? position : position - cells.columns();
    }

    /** The closest row where the whole model fits between the top and the bottom. */
    private double keepInside(double position) {
        return Math.max(radius(), Math.min(position, cells.rows() - 1 - radius()));
    }

    boolean hasCrossedEdge() {
        return crossedEdge;
    }

    /** Turns the model at once, and it wants to stay like that. */
    void face(Direction direction) {
        heading = direction.degrees();
        pilot.keepHeading();
    }

    /** The one of the eight directions closest to the heading: the one its pictures face. */
    Direction direction() {
        return Direction.closestTo(heading);
    }

    /** Half the width of the main piece. */
    int radius() {
        return pieces.get(0).sprite.getWidth(0) / 2;
    }

    /** Shows these pieces of the model and hides all the others. */
    void showOnly(Enum<?>... names) {
        for (Piece piece : pieces) {
            piece.shown = false;
        }
        for (Enum<?> name : names) {
            piece(name).shown = true;
        }
    }

    /** Makes one piece of the model collide or not. All of them do unless told otherwise. */
    void setSolid(Enum<?> name, boolean solid) {
        piece(name).solid = solid;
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

    /** Row where the model is seen: its anchor plus the lead, without leaving the world. */
    int paintedRow() {
        return (int) keepInside(rowAhead(0));
    }

    /** Column of the point some cells in front of the place where the model is seen. */
    int columnAhead(int distance) {
        return (int) Math.round(column) + along(direction().dx(), lead() + distance);
    }

    /** Row of the point some cells in front of the place where the model is seen. */
    int rowAhead(int distance) {
        return (int) Math.round(row) + along(direction().dy(), lead() + distance);
    }

    /**
     * The part of a distance that goes along one axis: all of it when facing straight, and the
     * distance by the cosine of 45 degrees on a diagonal, where both axes share it.
     *
     * @param axis how much the direction moves along the axis: -1, 0 or 1
     */
    private int along(int axis, int distance) {
        return (int) Math.round(axis * distance / Math.hypot(direction().dx(), direction().dy()));
    }

    /** Paints every piece that is shown. Painting changes nothing in the model. */
    void paint() {
        for (Piece piece : pieces) {
            piece.paint();
        }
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

    /** The models of the list that this one touches now, itself apart. */
    List<Model> collisions(List<? extends Model> models) {
        List<Model> touched = new ArrayList<>();
        for (Model other : models) {
            if (other != this && touches(other)) {
                touched.add(other);
            }
        }
        return touched;
    }

    /**
     * Whether this model and the other paint the same cell. The rectangles go first: they are quick
     * to compare and leave very few pieces to look at cell by cell.
     */
    boolean touches(Model other) {
        for (Piece mine : pieces) {
            for (Piece theirs : other.pieces) {
                if (mine.collides() && theirs.collides() && mine.isNear(theirs) && mine.touches(theirs)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Cells from one column to another by the shorter way round the world: negative to the left. Two
     * models on the left and right edges are close to each other.
     */
    private int shortWay(int from, int to) {
        int columns = cells.columns();
        return Math.floorMod(to - from + columns / 2, columns) - columns / 2;
    }

    /**
     * One piece of the model: a sprite in its place, and how it is now. It sees the direction and the
     * position of its model, so it goes wherever the model goes.
     */
    private final class Piece {
        /** The value of the enum of the model that names it. */
        private final Enum<?> name;
        private final Sprite sprite;
        /**
         * Position relative to the anchor in each of the eight directions, north first:
         * [direction]{x, y}. They are worked out once, so painting never repeats the trigonometry.
         */
        private final int[][] positions = new int[Direction.values().length][2];
        private boolean shown = true;
        /** Whether it collides, while it is shown. */
        private boolean solid = true;
        /** Ticks that each frame of its animation is seen. */
        private final int frameTicks;

        Piece(Enum<?> name, Sprite sprite, int x, int y, int frameTicks) {
            this.name = name;
            this.sprite = sprite;
            this.frameTicks = frameTicks;
            for (int d = 0; d < positions.length; d++) {
                double radians = Math.toRadians(d * 360.0 / positions.length);
                double cos = Math.cos(radians);
                double sin = Math.sin(radians);
                positions[d][0] = (int) Math.round(x * cos - y * sin);
                positions[d][1] = (int) Math.round(x * sin + y * cos);
            }
        }

        /**
         * The frame it shows now. Its animation starts with the state of the model, and after the last
         * frame it goes back to the first, unless the state has ended by then.
         */
        private int frame() {
            return (int) (stateTicks() / frameTicks % sprite.frameCount());
        }

        void paint() {
            if (shown) {
                cells.stamp(sprite, bitmap(), left(), top(), sprite.colorOf(frame()), CellGrid.MAX_INTENSITY);
            }
        }

        /** Bitmap it shows now. */
        private int bitmap() {
            return sprite.bitmapOf(direction(), frame());
        }

        private int width() {
            return sprite.getWidth(bitmap());
        }

        private int height() {
            return sprite.getHeight(bitmap());
        }

        /** Column where its bitmap starts, so that its centre falls in its place. */
        private int left() {
            return paintedColumn() + positions[direction().ordinal()][0] - width() / 2;
        }

        /** Row where its bitmap starts, so that its centre falls in its place. */
        private int top() {
            return paintedRow() + positions[direction().ordinal()][1] - height() / 2;
        }

        /** A hidden piece never collides. */
        boolean collides() {
            return shown && solid;
        }

        /** Whether its rectangle overlaps that of a piece of another model. */
        boolean isNear(Piece other) {
            int dx = shortWay(left(), other.left());
            int dy = other.top() - top();
            return dx < width() && dx + other.width() > 0 && dy < height() && dy + other.height() > 0;
        }

        /** Whether both paint the same cell. It looks only at the cells that both rectangles share. */
        boolean touches(Piece other) {
            int dx = shortWay(left(), other.left());
            int dy = other.top() - top();
            int right = Math.min(width(), dx + other.width());
            int bottom = Math.min(height(), dy + other.height());
            for (int y = Math.max(0, dy); y < bottom; y++) {
                for (int x = Math.max(0, dx); x < right; x++) {
                    if (isPainted(x, y) && other.isPainted(x - dx, y - dy)) {
                        return true;
                    }
                }
            }
            return false;
        }

        /** Whether it paints a cell of its rectangle, counted from the corner. */
        private boolean isPainted(int x, int y) {
            return sprite.getIntensity(bitmap(), x, y) > 0;
        }
    }
}
