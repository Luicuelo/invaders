package invaders;

import java.util.Random;

import invaders.Entities.Ship;

/**
 * The sky behind the game: when the ship goes one way the stars go the other, and new ones appear at
 * random where the sky opens. It is painted in the background layer of the grid, so nothing collides
 * with it.
 */
final class Background {
    private final CellGrid cells;
    private final Ship ship;
    private final Random random = new Random();
    /** Where the ship was the last time the sky moved. */
    private double lastColumn;
    private double lastRow;

    /** A sky already full of stars. */
    Background(CellGrid cells, Ship ship) {
        this.cells = cells;
        this.ship = ship;
        lastColumn = ship.column();
        lastRow = ship.row();
        move(cells.columns(), 0);    // the whole sky is new
    }

    /** One tick: the sky moves one cell for every two of the ship, so that the stars look far away. */
    void step() {
        int columns = (int) (ship.column() - lastColumn) / 2;
        int rows = (int) (ship.row() - lastRow) / 2;
        if (Math.abs(columns) > 5 || Math.abs(rows) > 5) {    // it has not flown: it has gone round the world, or home
            lastColumn = ship.column();
            lastRow = ship.row();
        } else if (columns != 0 || rows != 0) {
            lastColumn += columns * 2;
            lastRow += rows * 2;
            move(-columns, -rows);
        }
    }

    /** Moves the stars, and puts new ones in the cells that have come from outside. */
    private void move(int columns, int rows) {
        cells.scrollBackground(columns, rows);
        for (int y = 0; y < cells.rows(); y++) {
            for (int x = 0; x < cells.columns(); x++) {
                if (!cells.hasCell(x - columns, y - rows) && random.nextInt(1000) == 0) {
                    addStar(x, y);
                }
            }
        }
    }

    /** A star of one point, or of four together one time in four. */
    private void addStar(int column, int row) {
        int size = random.nextInt(4) == 0 ? 2 : 1;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                cells.setBackground(column + x, row + y, Palette.DARKGRAY.getIndex());
            }
        }
    }
}
