package invaders;

/**
 * The factory of the sprites of the game: it turns the text {@link Drawings} into the
 * bitmaps of a {@link Sprite}. The way of a drawing, step by step:
 * <ol>
 * <li>{@link #cellsOf} reads the text: each character becomes the intensity of one cell.
 * <li>{@link #rotate} turns the cells on a canvas SAMPLES times finer than the bitmap.
 * <li>{@link #shrink} goes back to one intensity per cell: the points of the cell vote it.
 * <li>{@link #magnify} repeats each cell to reach the size wanted.
 * </ol>
 * {@link #turn} chains the last three, and {@link #spriteOf} calls it for every frame and
 * direction.
 */
final class SpriteBuilder {
    /** Intensity of a contour cell; the fills are fractions of it. */
    private static final int SOLID = 255;
    /** Points per side of a cell on the canvas where drawings are turned: 4 by 4 in each cell. */
    private static final int SAMPLES = 4;
    /** Colour of each invader, in the order of {@link Drawings#INVADERS}. */
    private static final Palette[] INVADER_COLORS = {
            Palette.MAGENTA, Palette.SLATEBLUE, Palette.LIGHTSKYBLUE,
            Palette.YELLOW, Palette.LIME, Palette.RED
    };

    /**
     * The hull of the ship: one white frame, turned to every direction.
     *
     * @param scale cells of a bitmap per cell of the drawing
     */
    static Sprite hull(int scale) {
        return spriteOf(
                new int[][][] {cellsOf(Drawings.HULL)},
                new Palette[] {Palette.WHITE},
                16,
                scale);
    }

    /**
     * The flame of the thruster: two frames, the red fire and its yellow hot core, turned to
     * every direction.
     *
     * @param scale cells of a bitmap per cell of the drawing
     */
    static Sprite flame(int scale) {
        return spriteOf(
                new int[][][] {cellsOf(Drawings.FLAME), cellsOf(Drawings.FLAME_CORE)},
                new Palette[] {Palette.RED, Palette.YELLOW},
                16,
                scale);
    }

    /**
     * An invader: two frames in its colour, the same whichever way it faces.
     *
     * @param kind  which invader, from 0, the top row; see {@link Drawings#INVADERS}
     * @param scale cells of a bitmap per cell of the drawing
     */
    static Sprite invader(int kind, int scale) {
        String[][] frames = Drawings.INVADERS[kind];
        Palette color = INVADER_COLORS[kind];
        return spriteOf(
                new int[][][] {cellsOf(frames[0]), cellsOf(frames[1])},
                new Palette[] {color, color},
                1,
                scale);
    }

    /**
     * A full fuel tank: one still frame.
     *
     * @param scale cells of a bitmap per cell of the drawing
     */
    static Sprite fuelTank(int scale) {
        return fuel(Drawings.FUEL_TANK, scale);
    }

    /**
     * An empty fuel tank: the same picture, very faint.
     *
     * @param scale cells of a bitmap per cell of the drawing
     */
    static Sprite emptyFuelTank(int scale) {
        String[] faint = Drawings.FUEL_TANK.clone();
        for (int row = 0; row < faint.length; row++) {
            faint[row] = faint[row].replace('#', 'x');
        }
        return fuel(faint, scale);
    }

    /**
     * One column of the bar that shows the fuel left.
     *
     * @param scale cells of a bitmap per cell of the drawing
     */
    static Sprite fuelBar(int scale) {
        return fuel(Drawings.FUEL_BAR, scale);
    }

    /** Everything about the fuel is a still picture of the same colour. */
    private static Sprite fuel(String[] drawing, int scale) {
        return spriteOf(
                new int[][][] {cellsOf(drawing)},
                new Palette[] {Palette.LIGHTCORAL},
                1,
                scale);
    }

    /**
     * The explosion of an invader, in the colour of the invader it belongs to.
     *
     * @param kind  which invader's colour, from 0, the top row; see {@link Drawings#INVADERS}
     * @param scale cells of a bitmap per cell of the drawing
     */
    static Sprite explosion(int kind, int scale) {
        return explosion(INVADER_COLORS[kind], scale);
    }

    /**
     * An explosion: all the frames of {@link Drawings#EXPLOSION}, in the colour given.
     *
     * @param color colour of every frame
     * @param scale cells of a bitmap per cell of the drawing
     */
    static Sprite explosion(Palette color, int scale) {
        int count = Drawings.EXPLOSION.length;
        int[][][] frames = new int[count][][];
        Palette[] colors = new Palette[count];
        for (int i = 0; i < count; i++) {
            frames[i] = cellsOf(Drawings.EXPLOSION[i]);
            colors[i] = color;
        }
        return spriteOf(frames, colors, 1, scale);
    }

    /**
     * The bullet of the ship: one white frame, turned to every direction.
     *
     * @param scale cells of a bitmap per cell of the drawing
     */
    static Sprite bullet(int scale) {
        return spriteOf(
                new int[][][] {cellsOf(Drawings.BULLET)},
                new Palette[] {Palette.WHITE},
                16,
                scale);
    }

    /**
     * The bullet of an invader, in the colour of the invader it belongs to, turned to every
     * direction.
     *
     * @param kind  which invader's colour, from 0, the top row; see {@link Drawings#INVADERS}
     * @param scale cells of a bitmap per cell of the drawing
     */
    static Sprite invaderBullet(int kind, int scale) {
        return spriteOf(
                new int[][][] {cellsOf(Drawings.INVADER_BULLET)},
                new Palette[] {INVADER_COLORS[kind]},
                8,
                scale);
    }

    /**
     * A mine, in the colour of the invader it belongs to. It blinks and spins: each frame is
     * turned a little more than the one before, one filled and the next hollow. After a quarter of a
     * turn it looks the same again, so the frames end there.
     *
     * @param kind  which invader's colour, from 0, the top row; see {@link Drawings#INVADERS}
     * @param scale cells of a bitmap per cell of the drawing
     */
    static Sprite mine(int kind, int scale) {
        int[][][] frames = new int[6][][];
        Palette[] colors = new Palette[frames.length];
        for (int i = 0; i < frames.length; i++) {
            int[][] drawing = cellsOf(i % 2 == 0 ? Drawings.MINE_FILLED : Drawings.MINE_HOLLOW);
            frames[i] = turn(drawing, i * 90 / frames.length, 1);    // the scale comes later
            colors[i] = INVADER_COLORS[kind];
        }
        return spriteOf(frames, colors, 1, scale);
    }

    /**
     * The explosion of a mine: a flash that opens into a ring and cools down as it grows.
     *
     * @param scale cells of a bitmap per cell of the drawing
     */
    static Sprite mineExplosion(int scale) {
        String[][] frames = Drawings.MINE_EXPLOSION;
        return spriteOf(
                new int[][][] {cellsOf(frames[0]), cellsOf(frames[1]), cellsOf(frames[2]), cellsOf(frames[3])},
                new Palette[] {Palette.WHITE, Palette.YELLOW, Palette.ORANGE, Palette.RED},
                1,
                scale);
    }

    /**
     * The shield of an invader, in the colour of the invader that gives it.
     *
     * @param kind  colour of which invader, from 0, the top row; see {@link Drawings#INVADERS}
     * @param scale cells of a bitmap per cell of the drawing
     */
    static Sprite shield(int kind, int scale) {
        return shield(INVADER_COLORS[kind], scale);
    }

    /**
     * A shield: four frames, in which it grows and goes back to its size.
     *
     * @param color colour of every frame
     * @param scale cells of a bitmap per cell of the drawing
     */
    static Sprite shield(Palette color, int scale) {
        int[][] small = cellsOf(Drawings.OVAL_SHIELD[0]);
        int[][] medium = cellsOf(Drawings.OVAL_SHIELD[1]);
        int[][] big = cellsOf(Drawings.OVAL_SHIELD[2]);
        return spriteOf(
                new int[][][] {small, medium, big, medium},
                new Palette[] {color, color, color, color},
                1,
                scale);
    }

    /**
     * The ray that gives its shield to an invader: two frames, so that it trembles.
     *
     * @param kind  colour of which invader, from 0, the top row; see {@link Drawings#INVADERS}
     * @param scale cells of a bitmap per cell of the drawing
     */
    static Sprite shieldRay(int kind, int scale) {
        Palette color = INVADER_COLORS[kind];
        return spriteOf(
                new int[][][] {cellsOf(Drawings.SHIELD_RAY[0]), cellsOf(Drawings.SHIELD_RAY[1])},
                new Palette[] {color, color},
                1,
                scale);
    }

    /** The words of the end, in red; see {@link #growing}. */
    static Sprite gameOver(int... sizes) {
        return growing(Drawings.GAME_OVER, Palette.RED, sizes);
    }

    /** The word LEVEL and its number, in white; see {@link #growing}. */
    static Sprite level(int number, int... sizes) {
        String[] words = Drawings.LEVEL.clone();
        for (int row = 0; row < words.length; row++) {
            words[row] += "   ";
            for (char digit : String.valueOf(number).toCharArray()) {
                words[row] += " " + Drawings.DIGITS[digit - '0'][row];
            }
        }
        return growing(words, Palette.WHITE, sizes);
    }

    /**
     * Words with one frame for each size, so that they can grow.
     *
     * @param sizes cells of the bitmap per cell of the drawing, in each frame
     */
    private static Sprite growing(String[] words, Palette color, int... sizes) {
        int[][][] frames = new int[sizes.length][][];
        Palette[] colors = new Palette[sizes.length];
        for (int i = 0; i < sizes.length; i++) {
            frames[i] = magnify(cellsOf(words), sizes[i]);
            colors[i] = color;
        }
        return spriteOf(frames, colors, 1, 1);
    }

    /**
     * The ten digits, in white. Here the frames are not an animation: the frame is the digit.
     *
     * @param scale cells of a bitmap per cell of the drawing
     */
    static Sprite digits(int scale) {
        int[][][] frames = new int[Drawings.DIGITS.length][][];
        Palette[] colors = new Palette[frames.length];
        for (int digit = 0; digit < frames.length; digit++) {
            frames[digit] = cellsOf(Drawings.DIGITS[digit]);
            colors[digit] = Palette.WHITE;
        }
        return spriteOf(frames, colors, 1, scale);
    }

    /**
     * A sprite with every frame of its animation turned to a number of directions. The bitmaps
     * of a direction are stored together, one per frame and in order. A direction without
     * bitmaps of its own takes those of the previous one clockwise: with eight, NNE looks like N;
     * with one, the sprite looks the same whichever way it faces.
     *
     * @param frames         cells of each frame of the animation, drawn pointing north
     * @param colors         colour of each frame
     * @param directionCount directions with bitmaps of their own: 16, 8, 4 (N, E, S, W) or 1 (none)
     * @param scale          cells of a bitmap per cell of the drawing
     */
    private static Sprite spriteOf(int[][][] frames, Palette[] colors, int directionCount, int scale) {
        if (directionCount != 16 && directionCount != 8 && directionCount != 4 && directionCount != 1) {
            throw new IllegalArgumentException("A sprite has 16, 8, 4 or 1 directions, not " + directionCount);
        }
        int[][][] bitmaps = new int[directionCount * frames.length][][];
        // The frames go together, in order, and the whole group is repeated for each direction.
        // With two frames, A and B:
        //   bitmap     0    1    2    3    4    5   ...
        //   frame      A    B    A    B    A    B   ...
        //   direction  N    N    NE   NE   E    E   ...
        for (int d = 0; d < directionCount; d++) {
            double degrees = d * 360.0 / directionCount;
            for (int f = 0; f < frames.length; f++) {
                bitmaps[d * frames.length + f] = turn(frames[f], degrees, scale);
            }
        }
        Sprite sprite = new Sprite(bitmaps, colors);
        Direction[] all = Direction.values();
        for (int i = 0; i < all.length; i++) {
            int d = i * directionCount / all.length;
            sprite.setFirstBitmapForDirection(all[i], d * frames.length);
        }
        return sprite;
    }

    /** Intensities of the marks of a text drawing, in a square grid of its own size. */
    private static int[][] cellsOf(String[] rows) {
        int height = rows.length;
        int width = rows[0].length();
        for (String row : rows) {
            if (row.length() != width) {
                throw new IllegalArgumentException(
                        "Every row of a drawing must be " + width + " cells long");
            }
        }
        int side = sideOf(rows);
        int[][] cells = new int[side][side];
        int left = (side - width) / 2;
        int top = (side - height) / 2;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                cells[left + x][top + y] = intensityOf(rows[y].charAt(x));
            }
        }
        return cells;
    }

    /** Side of the square grid that holds a text drawing: the longest side of the drawing. */
    private static int sideOf(String[] rows) {
        return Math.max(rows[0].length(), rows.length);
    }

    /** Intensity a mark stands for; any other character leaves the cell alone. */
    private static int intensityOf(char mark) {
        int percent = switch (mark) {
            case '#' -> 100;
            case '*' -> 75;
            case 'X' -> 50;
            case 'x' -> 25;
            case '.' -> 15;
            default -> 0;
        };
        return (int) Math.round(SOLID * percent / 100.0);
    }

    /**
     * Turns a drawing by any angle, in three steps: it is turned on a canvas finer than the
     * bitmap, the canvas is shrunk to one value per cell, and the cells are magnified.
     *
     * @param drawing square grid of intensities, indexed x, y
     * @param degrees turn in degrees, clockwise on screen
     * @param scale   times each cell is repeated across and down in the final bitmap
     */
    private static int[][] turn(int[][] drawing, double degrees, int scale) {
        if (scale <= 0) {
            throw new IllegalArgumentException("The scale of a bitmap must be positive");
        }
        int[][] canvas = rotate(drawing, sideOfTurned(drawing.length, degrees), degrees);
        return magnify(shrink(canvas), scale);
    }

    /**
     * Side of the square that holds another square once turned: a tilted square needs more
     * room, up to 1.41 times its side at 45 degrees. It is always odd, so that there is a cell
     * right in the centre to turn about.
     */
    private static int sideOfTurned(int side, double degrees) {
        double radians = Math.toRadians(degrees);
        double span = side * (Math.abs(Math.cos(radians)) + Math.abs(Math.sin(radians)));
        int cells = (int) Math.ceil(span - 1e-9);    // forgives the rounding error of the sines
        return cells % 2 == 0 ? cells + 1 : cells;
    }

    /**
     * The drawing turned about the centre of a canvas with SAMPLES by SAMPLES points per cell.
     *
     * <p>It works backwards: instead of moving each cell of the drawing to its new place, which
     * would leave gaps, it visits every point of the canvas, undoes the turn, and looks at which
     * cell of the drawing was there. Every point gets its answer, so no gap is possible.
     *
     * @param cells side of the canvas, in cells
     */
    private static int[][] rotate(int[][] drawing, int cells, double degrees) {
        int side = cells * SAMPLES;
        int[][] canvas = new int[side][side];
        double cos = Math.cos(Math.toRadians(degrees));
        double sin = Math.sin(Math.toRadians(degrees));
        double centre = side / 2.0;
        int margin = (cells - drawing.length) / 2;    // empty cells around the drawing
        for (int y = 0; y < side; y++) {
            for (int x = 0; x < side; x++) {
                // From the centre of the canvas to the middle of this point.
                double dx = x + 0.5 - centre;
                double dy = y + 0.5 - centre;
                // The same point before the turn.
                double sourceX = centre + dx * cos + dy * sin;
                double sourceY = centre - dx * sin + dy * cos;
                // The cell of the drawing it falls in.
                int cellX = (int) Math.floor(sourceX / SAMPLES) - margin;
                int cellY = (int) Math.floor(sourceY / SAMPLES) - margin;
                if (cellX >= 0 && cellX < drawing.length && cellY >= 0 && cellY < drawing.length) {
                    canvas[x][y] = drawing[cellX][cellY];
                }
            }
        }
        return canvas;
    }

    /** The canvas reduced to one intensity per cell, which the points of the cell vote. */
    private static int[][] shrink(int[][] canvas) {
        int cells = canvas.length / SAMPLES;
        int[][] bitmap = new int[cells][cells];
        for (int cellY = 0; cellY < cells; cellY++) {
            for (int cellX = 0; cellX < cells; cellX++) {
                int[] counts = new int[SOLID + 1];    // points of the cell with each intensity
                for (int y = 0; y < SAMPLES; y++) {
                    for (int x = 0; x < SAMPLES; x++) {
                        counts[canvas[cellX * SAMPLES + x][cellY * SAMPLES + y]]++;
                    }
                }
                bitmap[cellX][cellY] = vote(counts);
            }
        }
        return bitmap;
    }

    /**
     * Intensity of a cell, from how many of its points have each intensity. Two rounds:
     * <ol>
     * <li>Background or drawing: when more than half of the points are empty the cell is
     * background, and keeps only a faint trace of the drawing that softens the edge.
     * <li>Which intensity of the drawing: the one with the most points wins, and the points of
     * the contour count twice, or else the fill would open gaps in it.
     * </ol>
     */
    private static int vote(int[] counts) {
        int points = SAMPLES * SAMPLES;
        int drawn = points - counts[0];
        if (counts[0] > drawn) {
            return (int) Math.round(SOLID / 2.0 * drawn / points);
        }
        int winner = SOLID;
        int most = counts[SOLID] * 2;
        for (int intensity = SOLID - 1; intensity > 0; intensity--) {
            if (counts[intensity] > most) {
                most = counts[intensity];
                winner = intensity;
            }
        }
        return winner;
    }

    /** The bitmap with every cell repeated scale times across and down. */
    private static int[][] magnify(int[][] bitmap, int scale) {
        int side = bitmap.length * scale;
        int[][] big = new int[side][side];
        for (int y = 0; y < side; y++) {
            for (int x = 0; x < side; x++) {
                big[x][y] = bitmap[x / scale][y / scale];
            }
        }
        return big;
    }
}