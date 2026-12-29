package game;

/**
 * Takes a model to what it wants. The model only knows how it is now; the pilot knows the heading
 * and the speed it wants, and brings the real ones closer to them, a little each time.
 *
 * <p>There are two ways of going to a cell:
 * <ul>
 * <li>Only in some directions, as the ship does in the sixteen: of them, it takes the closest to the
 * angle of the cell, and the model moves along it.
 * <li>At any angle, as the bullets do: the model moves along the very angle of the cell. Only its
 * picture faces the closest of the sixteen directions.
 * </ul>
 */
final class ModelPilot {
    private final Model model;
    /** Ticks between one turn and the next. */
    private final int ticksPerTurn;
    /** Degrees it turns at most in one turn. */
    private final double degreesPerTurn;
    /** Degrees between the directions it can take: 45, the eight main ones, unless told otherwise. */
    private double degreesApart = 45;

    /** The heading the model wants to have. */
    private double targetHeading;
    /** The speed it wants to have, as the ticks between its moves. */
    private int targetTicksPerMove;

    /** At first the model wants to go on as it is. */
    ModelPilot(Model model, int ticksPerTurn, double degreesPerTurn) {
        this.model = model;
        this.ticksPerTurn = ticksPerTurn;
        this.degreesPerTurn = degreesPerTurn;
        targetHeading = model.heading;
        targetTicksPerMove = model.ticksPerMove;
    }

    /** Lets the model take the sixteen directions, not only the eight main ones. */
    void allowSixteenDirections() {
        degreesApart = Direction.DEGREES_APART;
    }

    /** Lets the model move at any angle. */
    void allowAnyAngle() {
        degreesApart = 0;
    }

    /** The speed to reach: the fewer ticks between moves, the faster. */
    void setTargetTicksPerMove(int ticks) {
        targetTicksPerMove = ticks;
    }

    /** The model wants the heading it has now: it goes straight on. */
    void keepHeading() {
        targetHeading = model.heading;
    }

    /** Go towards a cell. */
    void aimAt(int x, int y) {
        double degrees = degreesTowards(x, y);
        targetHeading = degreesApart == 0 ? degrees : Math.round(degrees / degreesApart) * degreesApart;
    }

    /** Gives the model at once the heading it wants, without waiting for its turns. */
    void turnAtOnce() {
        model.heading = targetHeading;
    }

    /** When it is time, turns the model towards the heading it wants, the short way round. */
    void turn(long iterations) {
        if (iterations % ticksPerTurn == 0) {
            double degrees = shortTurn(model.heading, targetHeading);
            model.heading += Math.max(-degreesPerTurn, Math.min(degreesPerTurn, degrees));
        }
    }

    /** At each move, brings the speed of the model one tick closer to the one it wants. */
    void changeSpeed() {
        model.ticksPerMove += Integer.signum(targetTicksPerMove - model.ticksPerMove);
    }

    /** Angle of the line from the model to a cell, in degrees clockwise from north. */
    private double degreesTowards(int x, int y) {
        return Math.toDegrees(Math.atan2(x - model.column(), model.row() - y));
    }

    /** Degrees from one heading to another the short way round: from -180 to 180. */
    private static double shortTurn(double from, double to) {
        double degrees = (to - from) % 360;
        if (degrees > 180) {
            return degrees - 360;
        }
        return degrees <= -180 ? degrees + 360 : degrees;
    }
}
