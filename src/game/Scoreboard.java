package game;

/**
 * What the player needs to know, painted over the world: the points on the left, the lives in the
 * middle and the bullets on the right. It uses sprites without a {@link Model}, because nothing here
 * moves, turns or collides: they are stamped straight onto the grid.
 */
final class Scoreboard {
    /** Digits of the points, with zeros on the left. */
    private static final int DIGITS = 4;
    /** Cells from the edges of the world. */
    private static final int MARGIN = 8;
    /** Cells from one digit, one life and one bullet to the next. */
    private static final int DIGIT_WIDTH = 12;
    private static final int LIFE_WIDTH = 16;
    private static final int BULLET_WIDTH = 6;

    private final Sprite digits = SpriteBuilder.digits(2);
    /** The ship itself, at half its size. */
    private final Sprite life = SpriteBuilder.hull(1);
    private final Sprite bullet = SpriteBuilder.bullet(2);

    void paint(CellGrid cells, int points, int lives, int bullets) {
        paintNumber(cells, points);
        int livesLeft = (cells.columns() - lives * LIFE_WIDTH) / 2;
        for (int i = 0; i < lives; i++) {
            stamp(cells, life, 0, livesLeft + i * LIFE_WIDTH);
        }
        int bulletsRight = cells.columns() - MARGIN - bullet.getWidth(0);
        for (int i = 0; i < bullets; i++) {
            stamp(cells, bullet, 0, bulletsRight - i * BULLET_WIDTH);
        }
    }

    /** From the last digit to the first: the remainder of dividing by ten is the last one. */
    private void paintNumber(CellGrid cells, int number) {
        int rest = number;
        for (int i = DIGITS - 1; i >= 0; i--) {
            stamp(cells, digits, rest % 10, MARGIN + i * DIGIT_WIDTH);
            rest /= 10;
        }
    }

    private void stamp(CellGrid cells, Sprite sprite, int frame, int left) {
        cells.stamp(sprite, sprite.bitmapOf(Direction.N, frame), left, MARGIN,
                sprite.colorOf(frame), CellGrid.MAX_INTENSITY);
    }
}
