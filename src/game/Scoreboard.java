package game;

/**
 * What the player needs to know, painted over the world: the score on the left, the lives in the
 * middle, with the fuel under them, and the bullets on the right. It uses sprites without a {@link Model}, because nothing here
 * moves, turns or collides: they are stamped straight onto the grid.
 */
final class Scoreboard {
    /** Cells from the edges of the world. */
    private static final int MARGIN = 4;
    /** Cells from one life to the next. */
    private static final int LIFE_WIDTH = 16;

    private final CellGrid cells;
    private final Sprite digits = SpriteBuilder.digits(2);
    /** The ship itself, at the size of its drawing. */
    private final Sprite life = SpriteBuilder.hull(1);
    private final Sprite bullet = SpriteBuilder.bullet(2);
    private final Sprite fuelBar = SpriteBuilder.fuelBar(1);

    Scoreboard(CellGrid cells) {
        this.cells = cells;
    }

    /** @param fuel share of the fuel left, from 0 to 1 */
    void paint(int score, int lives, int bullets, double fuel) {
        paintNumber(score);
        paintFuel(fuel);
        int livesLeft = (cells.columns() - lives * LIFE_WIDTH) / 2;
        for (int i = 0; i < lives; i++) {
            stamp(life, 0, livesLeft + i * LIFE_WIDTH);
        }
        int bulletsRight = cells.columns() - MARGIN - bullet.getWidth(0);
        for (int i = 0; i < bullets; i++) {
            stamp(bullet, 0, bulletsRight - i * 6);
        }
    }

    /** A bar of sixty columns under the lives: bright, the fuel left; faint, what is missing. */
    private void paintFuel(double fuel) {
        int left = (cells.columns() - 60) / 2;
        for (int i = 0; i < 60; i++) {
            int intensity = i < fuel * 60 ? CellGrid.MAX_INTENSITY : CellGrid.MAX_INTENSITY / 4;
            cells.stamp(fuelBar, 0, left + i, MARGIN + 16, fuelBar.colorOf(0), intensity);
        }
    }

    /** From the last digit to the first: the remainder of dividing by ten is the last one. */
    private void paintNumber(int number) {
        int rest = number;
        for (int i = 3; i >= 0; i--) {    // four digits, with zeros on the left
            stamp(digits, rest % 10, MARGIN + i * 12);
            rest /= 10;
        }
    }

    private void stamp(Sprite sprite, int frame, int left) {
        cells.stamp(sprite, sprite.bitmapOf(Direction.N, frame), left, MARGIN,
                sprite.colorOf(frame), CellGrid.MAX_INTENSITY);
    }
}
