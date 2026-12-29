package game;

import java.util.Objects;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;

/**
 * Takes the picture the {@link CellGrid} paints and the sprites the {@link Simulation} stamps
 * and flushes them to the canvas in a single pass, so every picture shows the whole current
 * state. It also offers drawing primitives over the background layer of the grid.
 */
final class WorldRenderer {
    private final GraphicsContext graphics;
    private final int width;
    private final int height;
    private final int cellSize;
    private final WritableImage frameImage;
    private final PixelWriter pixelWriter;
    private final Sound sound;
    private final Keyboard keyboard;
    private CellGrid cells;
    private Simulation simulation;

    WorldRenderer(GraphicsContext graphics, int width, int height, int cellSize, Sound sound,
            Keyboard keyboard) {
        this.graphics = Objects.requireNonNull(graphics, "graphics");
        this.sound = Objects.requireNonNull(sound, "sound");
        this.keyboard = Objects.requireNonNull(keyboard, "keyboard");
        if (width <= 0 || height <= 0 || cellSize <= 0
                || (long) width * height > Integer.MAX_VALUE / CellGrid.BYTES_PER_PIXEL) {
            throw new IllegalArgumentException("Invalid dimensions or cell size");
        }
        this.width = width;
        this.height = height;
        this.cellSize = cellSize;
        frameImage = new WritableImage(width, height);
        pixelWriter = frameImage.getPixelWriter();
        reset();
    }

    /**
     * One simulation iteration, without touching the screen.
     *
     * @param iterations ticks taken so far, passed to the rules to time what happens
     */
    void step(long iterations) {
        simulation.step(iterations);
    }

    /** One picture of the current state of the world. */
    void paint() {
        renderFrame();
    }

    /** Forwards the choice of keyboard or mouse to the rules. */
    void setKeyboardMode(boolean on) {
        simulation.setKeyboardMode(on);
    }

    /** Forwards the mouse position, in canvas pixels, to the rules as cells. */
    void mouseMoved(double x, double y) {
        simulation.mouseMoved((int) (x / cellSize), (int) (y / cellSize));
    }

    /** Forwards the press of a mouse button to the rules. */
    void mousePressed() {
        simulation.mousePressed();
    }

    /** Forwards the release of a mouse button to the rules. */
    void mouseReleased() {
        simulation.mouseReleased();
    }

    /** Throws the world away and starts the simulation over from the beginning. */
    void reset() {
        cells = new CellGrid(height / cellSize, width / cellSize, cellSize);
        simulation = new Simulation(cells, sound, keyboard);
        renderFrame();
    }

    /** Paints one cell with the given palette index. */
    void drawPoint(int cellX, int cellY, int value) {
        requirePaletteValue(value);
        cells.setBackground(cellX, cellY, value);
    }

    /**
     * Traces a line between two cells with Bresenham's algorithm, with the
     * edges of {@link CellGrid}.
     */
    void drawLine(int x0, int y0, int x1, int y1, int value) {
        requirePaletteValue(value);
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int stepX = (x0 < x1) ? 1 : -1;
        int stepY = (y0 < y1) ? 1 : -1;
        int error = dx - dy;

        int x = x0;
        int y = y0;
        while (true) {
            cells.setBackground(x, y, value);
            if (x == x1 && y == y1) {
                return;
            }
            int twiceError = 2 * error;
            if (twiceError > -dy) {
                error -= dy;
                x += stepX;
            }
            if (twiceError < dx) {
                error += dx;
                y += stepY;
            }
        }
    }

    /**
     * Draws the outline of a rectangle.
     *
     * @param rectWidth  width in cells, greater than zero
     * @param rectHeight height in cells, greater than zero
     */
    void drawRect(int cellX, int cellY, int rectWidth, int rectHeight, int value) {
        requirePositiveExtent(rectWidth, "Width");
        requirePositiveExtent(rectHeight, "Height");
        int right = cellX + rectWidth - 1;
        int bottom = cellY + rectHeight - 1;
        drawLine(cellX, cellY, right, cellY, value);
        drawLine(cellX, cellY, cellX, bottom, value);
        drawLine(cellX, bottom, right, bottom, value);
        drawLine(right, cellY, right, bottom, value);
    }

    /** Fills a whole rectangle. */
    void fillRect(int cellX, int cellY, int rectWidth, int rectHeight, int value) {
        requirePaletteValue(value);
        requirePositiveExtent(rectWidth, "Width");
        requirePositiveExtent(rectHeight, "Height");
        int right = cellX + rectWidth - 1;
        for (int row = cellY; row < cellY + rectHeight; row++) {
            fillSpan(cellX, right, row, value);
        }
    }

    /** Draws the outline of a circle with the midpoint algorithm. */
    void drawCircle(int centerX, int centerY, int radius, int value) {
        requirePaletteValue(value);
        requireRadius(radius);
        int x = radius;
        int y = 0;
        int error = 1 - radius;
        while (x >= y) {
            cells.setBackground(centerX + x, centerY + y, value);
            cells.setBackground(centerX + y, centerY + x, value);
            cells.setBackground(centerX - y, centerY + x, value);
            cells.setBackground(centerX - x, centerY + y, value);
            cells.setBackground(centerX - x, centerY - y, value);
            cells.setBackground(centerX - y, centerY - x, value);
            cells.setBackground(centerX + y, centerY - x, value);
            cells.setBackground(centerX + x, centerY - y, value);

            y++;
            if (error < 0) {
                error += 2 * y + 1;
            } else {
                x--;
                error += 2 * (y - x) + 1;
            }
        }
    }

    /** Fills a circle with horizontal spans. */
    void fillCircle(int centerX, int centerY, int radius, int value) {
        requirePaletteValue(value);
        requireRadius(radius);
        int x = radius;
        int y = 0;
        int error = 1 - radius;
        while (x >= y) {
            fillSpan(centerX - x, centerX + x, centerY + y, value);
            fillSpan(centerX - x, centerX + x, centerY - y, value);
            fillSpan(centerX - y, centerX + y, centerY + x, value);
            fillSpan(centerX - y, centerX + y, centerY - x, value);

            y++;
            if (error < 0) {
                error += 2 * y + 1;
            } else {
                x--;
                error += 2 * (y - x) + 1;
            }
        }
    }

    /** Fills one row between two columns, with the edges of {@link CellGrid}. */
    private void fillSpan(int startX, int endX, int cellY, int value) {
        for (int column = startX; column <= endX; column++) {
            cells.setBackground(column, cellY, value);
        }
    }

    private void requirePaletteValue(int value) {
        if (value < 0 || value > 0xFF) {
            throw new IllegalArgumentException("Palette index must be between 0 and 255");
        }
    }

    private static void requirePositiveExtent(int extent, String name) {
        if (extent <= 0) {
            throw new IllegalArgumentException(name + " must be greater than zero");
        }
    }

    private static void requireRadius(int radius) {
        if (radius < 0) {
            throw new IllegalArgumentException("Radius cannot be negative");
        }
    }

    private void renderFrame() {
        // The entities stamp their pieces into the grid's layers; painting the grid mixes them.
        simulation.paint();
        cells.paint();
        simulation.paintImages();    // straight over the picture: they have colours of their own
        pixelWriter.setPixels(0, 0, width, height, PixelFormat.getByteBgraInstance(), cells.frameBuffer(), 0,
                width * CellGrid.BYTES_PER_PIXEL);
        present();
    }

    /** Shows the image on the canvas: it is opaque and covers it whole, so nothing needs clearing. */
    private void present() {
        graphics.drawImage(frameImage, 0, 0);
    }
}