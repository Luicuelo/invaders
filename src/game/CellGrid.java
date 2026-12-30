package game;

/**
 * The picture of the world, one colour per cell, made from layers of palette indices: the
 * background, and the sprites stamped over it. It knows nothing of the pixels of the screen.
 *
 * <p>{@link #stamp} writes sprites into the stamped layer, one palette index and one intensity
 * per cell; {@link #paint} then mixes the background and that layer into the picture, cell by
 * cell, each cell taking the colour of the background mixed towards the colour of the sprite by
 * its intensity, and leaves the stamped layer empty for the next picture.
 *
 * <p>Right joins left, so the bitmap of a sprite that lies over one of those edges is painted on both
 * sides. Top and bottom do not join: what falls past them is not painted.
 */
final class CellGrid {
    /** Highest intensity a cell is painted with. */
    static final int MAX_INTENSITY = 255;
    /** Bytes of a colour: blue, green, red and alpha. */
    static final int BYTES_PER_COLOR = 4;

    private final int rows;
    private final int columns;

    // background + cells × intensities ──paint()──▶ picture ──WorldRenderer.show()──▶ canvas
    /** Colour of each cell, row after row, once the layers are mixed. */
    private final byte[] picture;
    /** Palette index of each cell of the background. */
    private final byte[][] background;
    /** Palette index of the sprite stamped on each cell, until the next paint. */
    private final byte[][] cells;
    /** Share of the stamped colour mixed over the background, from 0 (none) to 255. */
    private final byte[][] intensities;
    /** Colour of the cell being written, kept to paint cells without allocating. */
    private final byte[] colorBuffer = new byte[BYTES_PER_COLOR];

    /**
     * @param rows    rows of cells
     * @param columns columns of cells
     */
    CellGrid(int rows, int columns) {
        if (rows <= 0 || columns <= 0) {
            throw new IllegalArgumentException("The world needs at least one cell");
        }
        if ((long) rows * columns > Integer.MAX_VALUE / BYTES_PER_COLOR) {
            throw new IllegalArgumentException("The world is too large: its picture does not fit in one array");
        }
        this.rows = rows;
        this.columns = columns;
        background = new byte[rows][columns];
        cells = new byte[rows][columns];
        intensities = new byte[rows][columns];
        picture = new byte[rows * columns * BYTES_PER_COLOR];
    }

    int rows() {
        return rows;
    }

    int columns() {
        return columns;
    }

    /** The colours to show, one per cell, row after row, as the last call to {@link #paint} left them. */
    byte[] picture() {
        return picture;
    }

    /** Writes a palette index in the background: past the right edge comes the left one, and past the top or bottom, nothing. */
    void setBackground(int cellX, int cellY, int value) {
        if (hasRow(cellY)) {
            background[cellY][wrapColumn(cellX)] = (byte) value;
        }
    }

    /**
     * Moves the whole background: what leaves the world is lost, and what comes from outside is empty.
     * It goes over the cells from the side they move to, so that each one is copied before another
     * is written on it.
     */
    void scrollBackground(int columnsRight, int rowsDown) {
        for (int i = 0; i < rows; i++) {
            int y = rowsDown > 0 ? rows - 1 - i : i;
            for (int j = 0; j < columns; j++) {
                int x = columnsRight > 0 ? columns - 1 - j : j;
                background[y][x] = hasCell(x - columnsRight, y - rowsDown)
                        ? background[y - rowsDown][x - columnsRight]
                        : 0;
            }
        }
    }

    /**
     * Mixes the layers into the picture, one cell at a time: the colour of the cell is the
     * background, mixed towards the colour stamped over it by its intensity. The stamped layer is
     * left empty for the next picture.
     */
    void paint() {
        for (int cellY = 0; cellY < rows(); cellY++) {
            for (int cellX = 0; cellX < columns(); cellX++) {
                byte[] backgroundColor = Palette.of(background[cellY][cellX]).getBytes();
                int intensity = intensities[cellY][cellX] & 0xFF;
                byte[] color = intensity == 0
                        ? backgroundColor
                        : mix(backgroundColor, 0, Palette.of(cells[cellY][cellX]).getBytes(), intensity);
                setPicture(cellX, cellY, color);
                intensities[cellY][cellX] = 0;
            }
        }
    }

    /**
     * Writes the colour and the intensity of one bitmap of a sprite into the stamped layer, over
     * the cells its square covers. The part of a bitmap that falls past the right edge is stamped
     * on the left one, and the other way round; the part past the top or the bottom is not
     * stamped. Where a cell already holds a stronger point, it keeps its colour and takes the
     * intensity halfway between both; a point as strong as the one there or stronger replaces it.
     *
     * @param sprite picture to stamp
     * @param bitmap bitmap of the sprite to paint; its frame gives the colour
     * @param left   column of the grid where the first column of the bitmap falls
     * @param top    row of the grid where the first row of the bitmap falls
     * @param fade   share of the intensity kept, from 0 (invisible) to {@link #MAX_INTENSITY}
     */
    void stamp(Sprite sprite, int bitmap, int left, int top, int fade) {
        Palette color = sprite.colorOf(bitmap);
        for (int row = 0; row < sprite.getHeight(bitmap); row++) {
            int cellY = top + row;
            if (!hasRow(cellY)) {
                continue;
            }
            for (int column = 0; column < sprite.getWidth(bitmap); column++) {
                int intensity = sprite.getIntensity(bitmap, column, row) * fade / MAX_INTENSITY;
                if (intensity > 0) {
                    int cellX = wrapColumn(left + column);
                    int current = intensities[cellY][cellX] & 0xFF;
                    if (intensity >= current) {
                        cells[cellY][cellX] = (byte) color.getIndex();
                        intensities[cellY][cellX] = (byte) intensity;
                    } else {
                        intensities[cellY][cellX] = (byte) ((current + intensity) / 2);
                    }
                }
            }
        }
    }

    /**
     * Paints one colour over one cell of the picture, mixed by the intensity: 0 leaves the cell alone
     * and {@link #MAX_INTENSITY} covers it. It goes after {@link #paint}, which would erase it.
     * Past the right edge comes the left one, and past the top or the bottom, nothing.
     */
    void stampPixel(int cellX, int cellY, byte[] color, int intensity) {
        if (!hasRow(cellY)) {
            return;
        }
        int column = wrapColumn(cellX);
        setPicture(column, cellY, mix(picture, position(column, cellY), color, intensity));
    }

    /** Whether a cell is in the world, without going round it. */
    boolean hasCell(int column, int row) {
        return column >= 0 && column < columns() && hasRow(row);
    }

    /** Whether a row is in the world. */
    private boolean hasRow(int row) {
        return row >= 0 && row < rows();
    }

    /** The column past the last is the first, and the one before the first is the last. */
    private int wrapColumn(int column) {
        return Math.floorMod(column, columns());
    }

    /**
     * {@code colorFrom + (colorToMix - colorFrom) * intensity / MAX_INTENSITY}: how far the cell
     * travels from the colour it has to the colour being painted over it. The array returned is
     * reused by the next call, so neither the palette nor the picture is ever written to.
     *
     * @param colorFrom  the colour already painted, in BGRA
     * @param offset     first byte of {@code colorFrom} to read
     * @param colorToMix the colour being painted over it, in BGRA
     * @param intensity  part of the distance covered, between 0 and {@link #MAX_INTENSITY}
     */
    private byte[] mix(byte[] colorFrom, int offset, byte[] colorToMix, int intensity) {
        for (int channel = 0; channel < 3; channel++) {
            int from = colorFrom[offset + channel] & 0xFF;
            int distance = (colorToMix[channel] & 0xFF) - from;
            colorBuffer[channel] = (byte) (from + distance * intensity / MAX_INTENSITY);
        }
        colorBuffer[3] = (byte) 0xFF;    // the alpha is always opaque, nothing is transparent
        return colorBuffer;
    }

    /** Writes the colour of one cell in the picture. */
    private void setPicture(int cellX, int cellY, byte[] color) {
        System.arraycopy(color, 0, picture, position(cellX, cellY), BYTES_PER_COLOR);
    }

    /** Where the colour of a cell starts in the picture. */
    private int position(int cellX, int cellY) {
        return (cellY * columns + cellX) * BYTES_PER_COLOR;
    }
}