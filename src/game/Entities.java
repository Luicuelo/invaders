package game;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import game.Sound.Instrument;
import game.Sound.Note;
import game.Sound.Tune;

/**
 * The things of this game, to be replaced when building another one: {@link Ship}, {@link Invader}
 * with its classes {@link Invader1} to {@link Invader6}, {@link Shield}, {@link Bullet}, and {@link InvaderBullet}
 * with a class for each type. Each one says how it looks, moves and sounds; what they have in common is in {@link Entity}.
 *
 * <p>It is also the factory that makes them: the rules ask it for the ship and the invaders, and it gives
 * them the world where they live, the sound and their scale. It also keeps them in layers to paint them:
 * see {@link Layer}.
 */
final class Entities {
    /** Cells of a bitmap per cell of a drawing: one leaves everything as it is drawn, two doubles it. */
    private static final int SCALE = 1;
    /** Invaders in each row; each class has its own row. */
    private static final int INVADERS_PER_ROW = 6;

    /** The order of painting: each layer goes over the ones before it. */
    private enum Layer {
        FUEL_TANKS, INVADER_SHIELDS, INVADERS, INVADER_BULLETS, SHIP_BULLETS, SHIP_SHIELD, SHIP, LEVEL_SIGN, GAME_OVER
    }

    private final CellGrid cells;
    private final Sound sound;
    /** The entities of each layer. An EnumMap goes through its keys in the order of the enum: the order of painting. */
    private final Map<Layer, List<? extends Entity>> layers = new EnumMap<>(Layer.class);

    Entities(CellGrid cells, Sound sound) {
        this.cells = cells;
        this.sound = sound;
    }

    /** Paints all the entities, layer by layer. */
    void paint() {
        for (List<? extends Entity> layer : layers.values()) {
            for (Entity entity : layer) {
                entity.paint();
            }
        }
    }

    /** The ship, with its bullets and its shield. */
    Ship ship() {
        Ship ship = new Ship(cells, sound, SCALE);
        layers.put(Layer.SHIP_BULLETS, ship.bullets);
        layers.put(Layer.SHIP_SHIELD, List.of(ship.shield));
        layers.put(Layer.SHIP, List.of(ship));
        return ship;
    }

    /** The four fuel tanks, one in each corner; the ones at the top, under the scoreboard. */
    List<FuelTank> fuelTanks() {
        int left = 12;
        int right = cells.columns() - 12;
        int top = 31;
        int bottom = cells.rows() - 9;
        List<FuelTank> tanks = List.of(
                new FuelTank(cells, sound, left, top, SCALE), new FuelTank(cells, sound, right, top, SCALE),
                new FuelTank(cells, sound, left, bottom, SCALE), new FuelTank(cells, sound, right, bottom, SCALE));
        layers.put(Layer.FUEL_TANKS, tanks);
        return tanks;
    }

    /** The sign of a level, under the invaders. It takes the place of the one before. */
    LevelSign levelSign(int level) {
        LevelSign sign = new LevelSign(cells, level);
        layers.put(Layer.LEVEL_SIGN, List.of(sign));
        return sign;
    }

    /** The words of the end, in the middle of the screen. */
    GameOver gameOver() {
        GameOver words = new GameOver(cells, sound);
        layers.put(Layer.GAME_OVER, List.of(words));
        return words;
    }

    /**
     * All the invaders, a row of each class, from the top one to the bottom one. They are gone until
     * {@link #lineUp} makes them appear.
     *
     * @param ship the one their bullets look for
     */
    List<Invader> invaders(Ship ship) {
        List<Invader> invaders = new ArrayList<>();
        for (int row = 0; row < Drawings.INVADERS.length; row++) {
            for (int i = 0; i < INVADERS_PER_ROW; i++) {
                Direction side = i % 2 == 0 ? Direction.W : Direction.E;
                invaders.add(invader(row, invaders, ship, side));
            }
        }
        layers.put(Layer.INVADER_SHIELDS, invaders.stream().map(invader -> invader.shield).toList());
        layers.put(Layer.INVADERS, invaders);
        layers.put(Layer.INVADER_BULLETS, invaders.stream().flatMap(invader -> invader.bullets.stream()).toList());
        return invaders;
    }

    /** Makes all the invaders appear in their places: one row below another, with half an invader between them. */
    void lineUp(List<Invader> invaders) {
        int left = cells.columns() / (INVADERS_PER_ROW + 1);
        int top = cells.rows() / (Drawings.INVADERS.length + 1);
        for (int i = 0; i < invaders.size(); i++) {
            Invader invader = invaders.get(i);
            invader.appear(left + i % INVADERS_PER_ROW * invader.spacing(),
                    top + i / INVADERS_PER_ROW * invader.spacing());
        }
    }

    /**
     * An invader of one class.
     *
     * @param kind     its class, from 0, the top row; see {@link Drawings#INVADERS}
     * @param invaders the list of all of them, which turn around together
     * @param ship     the one its bullets look for
     * @param side     where it fires if it is one of those that make a barrier: E or W
     */
    private Invader invader(int kind, List<Invader> invaders, Ship ship, Direction side) {
        return switch (kind) {
            case 0 -> new Invader1(cells, sound, invaders, ship, SCALE);
            case 1 -> new Invader2(cells, sound, invaders, ship, side, SCALE);
            case 2 -> new Invader3(cells, sound, invaders, SCALE);
            case 3 -> new Invader4(cells, sound, invaders, ship, SCALE);
            case 4 -> new Invader5(cells, sound, invaders, ship, side, SCALE);
            case 5 -> new Invader6(cells, sound, invaders, SCALE);
            default -> throw new IllegalArgumentException("There is no invader of class " + kind);
        };
    }

    /**
     * The ship of the player: a hull and, while it thrusts, the flame behind it. It carries five
     * bullets, always the same ones: each comes back to it some time after being fired. When it is
     * hit, it explodes like an invader, and when the explosion ends it comes back to where it
     * started.
     */
    static final class Ship extends Entity {
        /** The pieces of the ship. */
        private enum Part { HULL, FLAME, EXPLOSION }

        /** Ticks that each frame of a piece is seen. */
        private static final int FLAME_FRAME_TICKS = 2;
        private static final int EXPLOSION_FRAME_TICKS = 10;

        /** The states of the ship: at rest, with the thruster on, exploding, or gone, when the game is over. */
        enum State implements Entity.State {
            NORMAL(0), THRUSTING(0),
            EXPLODING(Drawings.EXPLOSION.length * EXPLOSION_FRAME_TICKS), GONE(0);

            private final int ticks;

            State(int ticks) {
                this.ticks = ticks;
            }

            @Override
            public int duration() {
                return ticks;
            }

            @Override
            public State nextState() {
                return NORMAL;
            }
        }

        /** Ticks between one move and the next with the thruster off. */
        private static final int TICKS_PER_MOVE = 5;
        /** Ticks between one turn and the next: with more, the ship feels heavier. */
        private static final int TICKS_PER_TURN = 3;

        /** Full tank: the thruster burns two units a tick, three seconds, and one comes back, in six. */
        private static final int FULL_TANK = 360;

        /** Its bullets, whatever each one is doing. */
        final List<Bullet> bullets = new ArrayList<>();
        /** Units of fuel left for the thruster. */
        private int fuel;
        /** It protects the ship when it appears and when it refuels. */
        final ShipShield shield;
        /** First tick when it can fire again. */
        private long nextShotTick;
        /** First tick when the keys can turn it again. */
        private long nextTurnTick;
        private final Sound sound;

        private Ship(CellGrid cells, Sound sound, int scale) {
            super(cells, TICKS_PER_MOVE, 1, TICKS_PER_TURN);
            this.sound = sound;
            Sprite hull = SpriteBuilder.hull(scale);
            addPiece(Part.HULL, hull, 0, 0);
            addPiece(Part.FLAME, SpriteBuilder.flame(scale), 0, hull.getHeight(0),    // one hull below
                    FLAME_FRAME_TICKS);
            addPiece(Part.EXPLOSION, SpriteBuilder.explosion(Palette.WHITE, scale), 0, 0,
                    EXPLOSION_FRAME_TICKS);
            setSolid(Part.FLAME, false);
            setSolid(Part.EXPLOSION, false);
            pilot.allowSixteenDirections();
            face(Direction.E);
            goHome();
            setState(State.NORMAL);
            for (int i = 0; i < 5; i++) {
                bullets.add(new Bullet(this, scale));
            }
            shield = new ShipShield(this, scale);
        }

        /** Where it appears, with the tank full: at the bottom of the screen, beside the left fuel tank. */
        private void goHome() {
            place(40, cells.rows() - 11);    // room for its shield, which is taller than the ship
            refuel();
        }

        /** It appears at home, shielded for a moment, with the tank full and every bullet ready. */
        void appear() {
            goHome();
            for (Bullet bullet : bullets) {
                bullet.setState(Bullet.State.READY);
            }
            shield.setState(ShipShield.State.UP);
        }

        /** What the ship shows, how it goes and what it sounds on entering each state. */
        @Override
        void enter(Entity.State next) {
            switch ((State) next) {
                case NORMAL -> {
                    showOnly(Part.HULL);
                    setCellsPerMove(1);
                    pilot.setTargetTicksPerMove(TICKS_PER_MOVE);
                }
                case THRUSTING -> {
                    showOnly(Part.HULL, Part.FLAME);
                    setCellsPerMove(1);
                    pilot.setTargetTicksPerMove(1);
                }
                case EXPLODING -> {
                    showOnly(Part.EXPLOSION);
                    setCellsPerMove(0);
                    pilot.setTargetTicksPerMove(TICKS_PER_MOVE);
                    sound.play(Instrument.EXPLOSION, 600, 750);    // a low noise that dies away
                }
                case GONE -> {
                    showOnly();    // nothing
                    shield.setState(ShipShield.State.DOWN);
                }
            }
        }

        /** On leaving the thruster its hiss stops; on leaving the explosion the ship appears again. */
        @Override
        void exit(Entity.State left) {
            if (left == State.THRUSTING) {
                sound.stop(Instrument.ENGINE);
            } else if (left == State.EXPLODING) {
                appear();
            }
        }

        @Override
        boolean step(long iterations) {
            if (state() == State.THRUSTING) {
                sound.start(Instrument.ENGINE, 1500);    // on every tick: a pause silences it
                fuel -= 2;
            } else if (!hasFullTank()) {
                fuel++;
            }
            for (Bullet bullet : bullets) {
                bullet.step(iterations);
            }
            shield.step(iterations);    // before the ship, to stop what would reach it
            boolean moved = super.step(iterations);
            shield.cover();
            return moved;
        }

        /** Whether something that touches it destroys it: not while it explodes or is shielded. */
        boolean canBeHit() {
            return state() != State.EXPLODING && shield.state() == ShipShield.State.DOWN;
        }

        /**
         * It wants to go towards a cell, and so do its bullets, but they turn so little that they nearly
         * always leave the world before they can turn back.
         */
        void aimAt(int column, int row) {
            pilot.aimAt(column, row);
            for (Bullet bullet : bullets) {
                bullet.pilot.aimAt(column, row);
            }
        }

        /** The keys turn it to the next direction: at once, and again every five ticks while held. */
        void turnTo(Direction next, long iterations) {
            if (iterations >= nextTurnTick) {
                nextTurnTick = iterations + 5;
                face(next);
            }
        }

        /** Whether it has a bullet ready and enough time has passed since the last shot. */
        boolean canFire(long iterations) {
            return state() != State.EXPLODING && ammo() > 0 && iterations >= nextShotTick;
        }

        /** Fires one of the bullets that are ready. */
        Bullet fire(long iterations) {
            nextShotTick = iterations + 10;    // at most six a second
            Bullet bullet = readyBullets().get(0);
            bullet.setState(Bullet.State.FLYING);
            return bullet;
        }

        /** Bullets left to fire. */
        int ammo() {
            return readyBullets().size();
        }

        private List<Bullet> readyBullets() {
            return bullets.stream().filter(bullet -> bullet.state() == Bullet.State.READY).toList();
        }

        /** Turns the thruster on, if there is fuel, or off, unless the ship is exploding. */
        void thrust(boolean on) {
            if (state() != State.EXPLODING) {
                setState(on && hasFuel() ? State.THRUSTING : State.NORMAL);
            }
        }

        /** To go on it needs a drop; to start, half a second of recharge, or it would stutter when empty. */
        private boolean hasFuel() {
            return fuel >= (state() == State.THRUSTING ? 2 : 30);
        }

        boolean hasFullTank() {
            return fuel == FULL_TANK;
        }

        void refuel() {
            fuel = FULL_TANK;
        }

        /** Share of the fuel left, from 0 to 1. */
        double fuelLeft() {
            return (double) fuel / FULL_TANK;
        }
    }

    /**
     * The shield of the ship: it covers the ship for a second when it appears, so that it does not
     * die at once, and when it refuels. Meanwhile the ship can move and fire.
     */
    static final class ShipShield extends Entity {
        /** The only piece of the shield. */
        private enum Part { OVAL }

        /** The states of the shield: up for a second, and down. */
        enum State implements Entity.State {
            UP(60), DOWN(0);

            private final int ticks;

            State(int ticks) {
                this.ticks = ticks;
            }

            @Override
            public int duration() {
                return ticks;
            }

            @Override
            public State nextState() {
                return DOWN;
            }
        }

        /** The ship it covers. */
        private final Ship ship;

        private ShipShield(Ship ship, int scale) {
            super(ship.cells, 1, 0);    // it does not move: the ship takes it along
            this.ship = ship;
            // Always facing north, it is painted one cell up: see Entity.lead. So one cell down here.
            addPiece(Part.OVAL, SpriteBuilder.shield(Palette.WHITE, scale), 0, 1, 5);
            cover();
            setState(State.UP);
        }

        /** Goes where the ship is. */
        void cover() {
            place(ship.paintedColumn(), ship.paintedRow());
        }

        @Override
        void enter(Entity.State next) {
            switch ((State) next) {
                case UP -> showOnly(Part.OVAL);
                case DOWN -> showOnly();    // nothing
            }
        }
    }

    /**
     * A fuel tank: when the ship touches it, it fills up the ship and is left empty, very faint, for
     * six seconds.
     */
    static final class FuelTank extends Entity {
        /** The pieces of the tank: only one is seen at a time. */
        private enum Part { FULL, EMPTY }

        /** The states of the tank: ready to be used, or filling up again. */
        enum State implements Entity.State {
            FULL(0), EMPTY(360);

            private final int ticks;

            State(int ticks) {
                this.ticks = ticks;
            }

            @Override
            public int duration() {
                return ticks;
            }

            @Override
            public State nextState() {
                return FULL;
            }
        }

        /** Ticks when each bell rings after using it: closer and closer. */
        private static final List<Long> BELL_TICKS = List.of(0L, 18L, 32L, 42L, 49L, 54L, 58L);
        /** The bells, one note for each of those ticks, higher and higher. */
        private final Tune bells = new Tune(Instrument.BELL, 50,
                Note.G.hz(5), Note.C.hz(6), Note.E.hz(6), Note.G.hz(6), Note.C.hz(7), Note.E.hz(7), Note.G.hz(7));
        private final Sound sound;

        private FuelTank(CellGrid cells, Sound sound, int column, int row, int scale) {
            super(cells, 1, 0);    // it never moves
            this.sound = sound;
            addPiece(Part.FULL, SpriteBuilder.fuelTank(scale), 0, 0);
            addPiece(Part.EMPTY, SpriteBuilder.emptyFuelTank(scale), 0, 0);
            setSolid(Part.EMPTY, false);
            place(column, row);
            setState(State.FULL);
        }

        @Override
        void enter(Entity.State next) {
            switch ((State) next) {
                case FULL -> showOnly(Part.FULL);
                case EMPTY -> showOnly(Part.EMPTY);
            }
        }

        /** After being used, it rings its bells. */
        @Override
        boolean step(long iterations) {
            if (state() == State.EMPTY && BELL_TICKS.contains(stateTicks())) {
                bells.playNext(sound);
            }
            return super.step(iterations);
        }
    }

    /**
     * A marching invader: it walks in the direction all invaders share. At the edge it turns them
     * around and takes them all one row down, or up once they have reached the bottom. When it is hit, it explodes and
     * then is gone until the next level. Each class of invader extends this one with its own sprite and colour.
     */
    static class Invader extends Entity {
        /**
         * The march, one note per step, common to all the invaders. The notes are those of the 1978
         * arcade machine, which was a little out of tune, put in tune and one octave lower. Each one
         * lasts 67 ms, four frames of that machine.
         */
        static final Tune MARCH = new Tune(Instrument.MARCH, 67,
                Note.D.hz(1), Note.C.hz(1), Note.B.hz(0), Note.A_SHARP.hz(0));

        /** The pieces of the invader. */
        private enum Part { BODY, EXPLOSION }

        /** Ticks between one step and the next while all of them are alive. */
        static final int TICKS_PER_MOVE = 10;

        /** Ticks that each frame of a piece is seen: at first the legs change with each step. */
        private static final int BODY_FRAME_TICKS = TICKS_PER_MOVE;
        private static final int EXPLOSION_FRAME_TICKS = 10;

        /**
         * The states of an invader: on the march, exploding, and gone, when the explosion ends.
         */
        enum State implements Entity.State {
            MARCH(0), EXPLODING(Drawings.EXPLOSION.length * EXPLOSION_FRAME_TICKS), GONE(0);

            private final int ticks;

            State(int ticks) {
                this.ticks = ticks;
            }

            @Override
            public int duration() {
                return ticks;
            }

            @Override
            public State nextState() {
                return GONE;
            }
        }

        /** Cells of each step: four of its drawing. */
        private final int stride;
        /** Where it goes when it changes row, the same for all: S, down, or N, up. */
        private Direction rowChange = Direction.S;
        /** The list of all the invaders, the ones it gives the direction to when it turns. */
        private final List<Invader> invaders;
        /** Its bullets, whatever each one is doing. Each class of invader adds its own. */
        final List<InvaderBullet> bullets = new ArrayList<>();
        /** It rises to stop the bullets of the ship, while it has shields left. */
        final Shield shield;
        /** What it adds to the score of the player when it is shot down. */
        final int score;
        /**
         * The sound of its explosion, one falling note per frame. Each invader has its own, so that
         * two exploding at once do not take notes from each other.
         */
        private final Tune blop = new Tune(Instrument.BLOP, 80,
                Note.C.hz(5), Note.G.hz(4), Note.C.hz(4));
        private final Sound sound;

        /**
         * @param kind     its class, from 0, the top row; see {@link Drawings#INVADERS}
         * @param invaders the list of all the invaders
         */
        private Invader(CellGrid cells, int kind, Sound sound, List<Invader> invaders,
                int scale, int score) {
            super(cells, TICKS_PER_MOVE, 4 * scale);
            stride = 4 * scale;
            addPiece(Part.BODY, SpriteBuilder.invader(kind, scale), 0, 0, BODY_FRAME_TICKS);
            addPiece(Part.EXPLOSION, SpriteBuilder.explosion(kind, scale), 0, 0, EXPLOSION_FRAME_TICKS);
            this.sound = sound;
            this.invaders = invaders;
            this.score = score;
            setSolid(Part.EXPLOSION, false);
            setState(State.GONE);
            shield = new Shield(this, kind, scale);
        }

        /** Its bullets, if they are mines, which can be shot. Only some classes of invader have them. */
        List<InvaderBullet> getMines() {
            return List.of();
        }

        /** It appears in a place, as at the start of the game: marching slowly to the right, with nothing fired. */
        void appear(int column, int row) {
            place(column, row);
            face(Direction.E);
            rowChange = Direction.S;
            ticksPerMove = TICKS_PER_MOVE;
            setState(State.MARCH);
            shield.cover();
            for (InvaderBullet bullet : bullets) {
                bullet.setState(InvaderBullet.State.READY);
            }
        }

        /** What the invader shows and how it goes on entering each state. */
        @Override
        void enter(Entity.State next) {
            switch ((State) next) {
                case GONE -> showOnly();    // nothing
                case MARCH -> {
                    showOnly(Part.BODY);
                    setCellsPerMove(stride);
                }
                case EXPLODING -> {
                    showOnly(Part.EXPLOSION);
                    setCellsPerMove(0);
                }
            }
        }

        /**
         * One tick, according to its state: on the march it walks, and while it explodes it plays a note with each new frame. With each step it tries to fire.
         *
         * @return whether it has walked on this tick, which is when its step of the march sounds
         */
        @Override
        boolean step(long iterations) {
            for (InvaderBullet bullet : bullets) {
                bullet.step(iterations);    // they fly on even when the invader is gone
            }
            shield.step(iterations);    // before the invader, to stop the bullets that would reach it
            switch ((State) state()) {
                case EXPLODING -> {
                    if (stateTicks() % EXPLOSION_FRAME_TICKS == 0) {
                        blop.playNext(sound);
                    }
                }
                case MARCH, GONE -> { }    // nothing else
            }
            boolean walked = super.step(iterations) && state() == State.MARCH;
            shield.cover();
            if (walked) {
                for (InvaderBullet bullet : bullets) {
                    bullet.tryToFire(iterations);
                }
            }
            return walked;
        }

        /**
         * Raises its shield, if it is not up and it has any left. The invader on the side away from the
         * ship gives it: without that one, there is no shield.
         */
        void raiseShield(Ship ship) {
            Direction side = ship.row() < row() ? Direction.S : Direction.N;
            if (state() == State.MARCH && !shield.isUp() && shield.shieldsLeft > 0 && hasNeighbour(side)) {
                shield.riseFrom(side);
            }
        }

        /** Whether the invader of the next row, up (N) or down (S), is alive. It may be one step ahead or behind. */
        private boolean hasNeighbour(Direction side) {
            double nextRow = row() + side.dy() * spacing();
            return invaders.stream().anyMatch(other -> other.state() == State.MARCH
                    && Math.abs(other.column() - column()) <= stride && other.row() == nextRow);
        }

        /** How many times its shield can rise before it has to reload: the more, the harder the game. */
        void setShieldCount(int count) {
            shield.maxShields = count;
            shield.shieldsLeft = count;
            shield.setState(Shield.State.READY);
        }

        /** Cells from one invader to the next, across and down: its width and half of it. */
        int spacing() {
            return 3 * radius();
        }

        /**
         * If moving on would leave the invader within one sprite of the edge, it orders every
         * invader to turn around and to change row. It has to be asked to all of them before
         * anybody moves, so that they turn together.
         */
        void turnAtEdge() {
            int margin = 2 * radius();
            boolean blocked = switch (direction()) {
                case E -> column() + stride > cells.columns() - margin;
                case W -> column() - stride < margin;
                default -> false;
            };
            if (state() != State.MARCH || !blocked) {
                return;
            }
            boolean noRowsLeft = invaders.stream().anyMatch(Invader::isInLastRow);
            for (Invader invader : invaders) {
                invader.face(invader.direction().opposite());
                if (noRowsLeft) {
                    invader.rowChange = invader.rowChange.opposite();
                }
                invader.changeRow();
            }
        }

        /** Whether it cannot change row any more: the first row and the last one are left free. */
        private boolean isInLastRow() {
            double next = row() + rowChange.dy() * stride;
            return state() == State.MARCH && (next < spacing() || next > cells.rows() - spacing());
        }

        private void changeRow() {
            if (state() == State.MARCH) {
                place((int) column(), (int) (row() + rowChange.dy() * stride));
            }
        }
    }

    /** The one-eyed walker invader, in magenta. It fires a {@link VerticalMine}. */
    static final class Invader1 extends Invader {
        private Invader1(CellGrid cells, Sound sound, List<Invader> invaders, Ship ship, int scale) {
            super(cells, 0, sound, invaders, scale, 10);
            bullets.add(new VerticalMine(this, ship, SpriteBuilder.mine(0, scale), SpriteBuilder.mineExplosion(scale)));
        }

        @Override
        List<InvaderBullet> getMines() {
            return bullets;
        }
    }

    /** The long-armed invader, in slate blue. It fires a {@link BarrierBullet}. */
    static final class Invader2 extends Invader {
        private Invader2(CellGrid cells, Sound sound, List<Invader> invaders, Ship ship, Direction side,
                int scale) {
            super(cells, 1, sound, invaders, scale, 15);
            bullets.add(new BarrierBullet(this, ship, side, SpriteBuilder.invaderBullet(1, scale)));
        }
    }

    /** The crab invader, in light sky blue. It fires a {@link RandomBullet}. */
    static final class Invader3 extends Invader {
        private Invader3(CellGrid cells, Sound sound, List<Invader> invaders, int scale) {
            super(cells, 2, sound, invaders, scale, 15);
            bullets.add(new RandomBullet(this, SpriteBuilder.invaderBullet(2, scale)));
        }
    }

    /** The horned invader, in yellow. It fires an {@link AimedBullet}. */
    static final class Invader4 extends Invader {
        private Invader4(CellGrid cells, Sound sound, List<Invader> invaders, Ship ship, int scale) {
            super(cells, 3, sound, invaders, scale, 20);
            bullets.add(new AimedBullet(this, ship, SpriteBuilder.invaderBullet(3, scale)));
        }
    }

    /** The dancing invader, in lime. It fires a {@link BarrierBullet}. */
    static final class Invader5 extends Invader {
        private Invader5(CellGrid cells, Sound sound, List<Invader> invaders, Ship ship, Direction side,
                int scale) {
            super(cells, 4, sound, invaders, scale, 15);
            bullets.add(new BarrierBullet(this, ship, side, SpriteBuilder.invaderBullet(4, scale)));
        }
    }

    /** The runner invader, in red. It fires a {@link DriftingMine}. */
    static final class Invader6 extends Invader {
        private Invader6(CellGrid cells, Sound sound, List<Invader> invaders, int scale) {
            super(cells, 5, sound, invaders, scale, 10);
            bullets.add(new DriftingMine(this, SpriteBuilder.mine(5, scale), SpriteBuilder.mineExplosion(scale)));
        }

        @Override
        List<InvaderBullet> getMines() {
            return bullets;
        }
    }

    /**
     * A bullet of the ship: a stick that flies almost straight, faster than the ship. It is never
     * destroyed: when it hits something or leaves the world it reloads, and it can be fired again.
     */
    static final class Bullet extends Entity {
        /** The only piece of the bullet. */
        private enum Part { STICK }

        /** The states of a bullet: waiting in the ship, in flight, or reloading for a second. */
        enum State implements Entity.State {
            READY(0), FLYING(0), RELOADING(60);

            private final int ticks;

            State(int ticks) {
                this.ticks = ticks;
            }

            @Override
            public int duration() {
                return ticks;
            }

            @Override
            public State nextState() {
                return READY;
            }
        }

        /** The ship that fires it. */
        private final Ship ship;

        private Bullet(Ship ship, int scale) {
            super(ship.cells, 1, 0,    // it moves on every tick, but only once it is fired
                    1, 1);    // it turns on every tick, but too little to come back to the mouse
            addPiece(Part.STICK, SpriteBuilder.bullet(scale), 0, 0);
            this.ship = ship;
            pilot.allowAnyAngle();
            setState(State.READY);
        }

        /** Only in flight is it seen, and only what is seen collides. */
        @Override
        void enter(Entity.State next) {
            switch ((State) next) {
                case READY, RELOADING -> {
                    showOnly();    // nothing
                    setCellsPerMove(0);
                }
                case FLYING -> {
                    showOnly(Part.STICK);
                    setCellsPerMove(3);
                    leaveFromNose();
                    // The values of the shot of the Asteroids arcade machine.
                    ship.sound.slide(Instrument.LASER, 820, 110, 280);
                }
            }
        }

        /**
         * It starts where the ship ends, going forwards. Near the left or right edge that may be
         * past it, and so on the other side of the world.
         */
        private void leaveFromNose() {
            face(ship.direction());
            int distance = ship.radius() + radius();
            place(Math.floorMod(ship.columnAhead(distance), cells.columns()), ship.rowAhead(distance));
        }

        /** A bullet that leaves the world reloads. */
        @Override
        boolean step(long iterations) {
            boolean moved = super.step(iterations);
            if (state() == State.FLYING && hasCrossedEdge()) {
                setState(State.RELOADING);
            }
            return moved;
        }
    }

    /**
     * A shield of an invader: an oval that covers it, given with a ray by the invader above or by the
     * one below. Each time it rises it spends one of the shields left, even if nothing hits it, and it
     * can stop one bullet of the ship. Each five seconds without rising it gets one back.
     */
    static final class Shield extends Entity {
        /** The pieces of the shield: they have the colour of the invader that gives it. */
        private enum Part { OVAL_FROM_ABOVE, RAY_FROM_ABOVE, OVAL_FROM_BELOW, RAY_FROM_BELOW }

        /** Ticks that each frame of a piece is seen. */
        private static final int OVAL_FRAME_TICKS = 5;
        private static final int RAY_FRAME_TICKS = 3;

        /**
         * The states of a shield: with all its shields, up, seen a little longer after stopping a bullet,
         * and reloading, when it can rise too if it has any left. The oval grows and shrinks once while it
         * is up, and once more when hit.
         */
        enum State implements Entity.State {
            READY(0), UP(4 * OVAL_FRAME_TICKS), HIT(4 * OVAL_FRAME_TICKS), RELOADING(300);

            private final int ticks;

            State(int ticks) {
                this.ticks = ticks;
            }

            @Override
            public int duration() {
                return ticks;
            }

            @Override
            public State nextState() {
                return this == RELOADING ? READY : RELOADING;
            }
        }

        /** The invader it covers. */
        private final Invader invader;
        /** The most shields it can have. */
        private int maxShields = 2;
        /** Times it can still rise. */
        private int shieldsLeft = maxShields;

        /** @param kind class of the invader it covers, from 0, the top row */
        private Shield(Invader invader, int kind, int scale) {
            super(invader.cells, 1, 0);    // it does not move: the invader takes it along
            this.invader = invader;
            int halfway = invader.spacing() / 2;    // to the next invader, where the ray is
            // Always facing north, it is painted one cell up: see Entity.lead. So one cell down here.
            if (kind > 0) {
                addPiece(Part.OVAL_FROM_ABOVE, SpriteBuilder.shield(kind - 1, scale), 0, 1, OVAL_FRAME_TICKS);
                addPiece(Part.RAY_FROM_ABOVE, SpriteBuilder.shieldRay(kind - 1, scale), 0, 1 - halfway,
                        RAY_FRAME_TICKS);
                setSolid(Part.RAY_FROM_ABOVE, false);
            }
            if (kind < Drawings.INVADERS.length - 1) {
                addPiece(Part.OVAL_FROM_BELOW, SpriteBuilder.shield(kind + 1, scale), 0, 1, OVAL_FRAME_TICKS);
                addPiece(Part.RAY_FROM_BELOW, SpriteBuilder.shieldRay(kind + 1, scale), 0, 1 + halfway,
                        RAY_FRAME_TICKS);
                setSolid(Part.RAY_FROM_BELOW, false);
            }
            cover();
            setState(State.READY);
        }

        /** Goes where its invader is. */
        void cover() {
            place(invader.paintedColumn(), invader.paintedRow());
        }

        /** Whether it can stop a bullet. */
        boolean isUp() {
            return state() == State.UP;
        }

        /** Goes up, given by the invader above (N) or by the one below (S). */
        void riseFrom(Direction side) {
            shieldsLeft--;
            setState(State.UP);
            if (side == Direction.N) {
                showOnly(Part.OVAL_FROM_ABOVE, Part.RAY_FROM_ABOVE);
            } else {
                showOnly(Part.OVAL_FROM_BELOW, Part.RAY_FROM_BELOW);
            }
        }

        @Override
        void enter(Entity.State next) {
            switch ((State) next) {
                case READY -> {
                    showOnly();    // nothing
                    shieldsLeft = Math.min(shieldsLeft + 1, maxShields);    // each reload gives one
                    if (shieldsLeft < maxShields) {
                        setState(State.RELOADING);
                    }
                }
                case RELOADING -> showOnly();    // nothing
                case UP -> { }    // what it shows depends on who gives it: see riseFrom
                case HIT -> {
                    // The fewer shields left, the higher the knock: from 400 Hz with four to 800 with none.
                    double hz = 800 - 100 * shieldsLeft;
                    invader.sound.slide(Instrument.CLONK, hz, hz / 3, 100);    // it sinks at once
                }
            }
        }
    }

    /**
     * A bullet of an invader: it only flies in the eight main directions. The invader tries to fire it
     * with each step, and a die decides whether it leaves. When it hits the ship or leaves the
     * world, it can be fired again. Each type of bullet extends this one with its own die, its own way
     * of aiming and, if it is not the normal one, its own speed.
     */
    abstract static class InvaderBullet extends Entity {
        /** The pieces of the bullet. Only the mine has an explosion. */
        enum Part { BODY, EXPLOSION }

        /** Ticks that each frame of a piece is seen. */
        private static final int BODY_FRAME_TICKS = 15;
        static final int EXPLOSION_FRAME_TICKS = 6;

        /** The states of the bullet: waiting in the invader, in flight, or exploding, only the mine. */
        enum State implements Entity.State {
            READY(0), FLYING(0), EXPLODING(Drawings.MINE_EXPLOSION.length * EXPLOSION_FRAME_TICKS);

            private final int ticks;

            State(int ticks) {
                this.ticks = ticks;
            }

            @Override
            public int duration() {
                return ticks;
            }

            @Override
            public State nextState() {
                return READY;
            }
        }

        /** The invader that fires it. */
        final Invader invader;
        /** The die has this many sides, and the bullet leaves with only one of them. */
        private final int dieSides;
        /** Cells it advances in one move, once it is fired. */
        private final int speed;
        private final Random random = new Random();

        /** A bullet with a speed of its own: {@code speed} cells every {@code ticksPerMove} ticks. */
        private InvaderBullet(Invader invader, Sprite body, int dieSides, int speed, int ticksPerMove) {
            super(invader.cells, ticksPerMove, 0);    // it moves only once it is fired
            this.invader = invader;
            this.dieSides = dieSides;
            this.speed = speed;
            addPiece(Part.BODY, body, 0, 0, BODY_FRAME_TICKS);
            setState(State.READY);
        }

        /** A bullet with the normal speed. */
        private InvaderBullet(Invader invader, Sprite body, int dieSides) {
            this(invader, body, dieSides, 2, 2);
        }

        /** Faces where it has to go, when it has just left the invader. */
        abstract void aim();

        /** One of the ways of aiming: any of the eight main directions. */
        void faceAtRandom() {
            Direction[] all = Direction.values();
            face(all[2 * random.nextInt(all.length / 2)]);    // one in two: the main ones
        }

        /** Rolls the die, if the bullet is ready, and fires it when the lucky side comes up. */
        void tryToFire(long iterations) {
            if (state() == State.READY && random.nextInt(dieSides) == 0) {
                setState(State.FLYING);
            }
        }

        /** What the bullet does when it hits something: it is over, and can be fired again. */
        void burst() {
            setState(State.READY);
        }

        /** Only in flight is it seen, and only what is seen collides. */
        @Override
        void enter(Entity.State next) {
            switch ((State) next) {
                case READY -> {
                    showOnly();    // nothing
                    setCellsPerMove(0);
                }
                case FLYING -> {
                    showOnly(Part.BODY);
                    setCellsPerMove(speed);
                    place(invader.paintedColumn(), invader.paintedRow());
                    aim();
                }
                case EXPLODING -> { }    // only the mine explodes, and it says how
            }
        }

        /** A bullet that leaves the world can be fired again. */
        @Override
        boolean step(long iterations) {
            boolean moved = super.step(iterations);
            if (moved && hasCrossedEdge()) {
                setState(State.READY);
            }
            return moved;
        }
    }

    /** It goes to the place where the ship is when it is fired, and never turns. */
    static final class AimedBullet extends InvaderBullet {
        private final Ship ship;

        private AimedBullet(Invader invader, Ship ship, Sprite stick) {
            super(invader, stick, 8);
            this.ship = ship;
        }

        @Override
        void aim() {
            pilot.aimAt(ship.paintedColumn(), ship.paintedRow());
            pilot.turnAtOnce();
        }
    }

    /**
     * A piece of a barrier: when the ship is at the height of the row above or below, the whole row
     * fires at once, some to the left and others to the right. Then it takes a while to do it again.
     */
    static final class BarrierBullet extends InvaderBullet {
        private final Ship ship;
        /** Where it goes: E or W. */
        private final Direction side;
        /** First tick when it can be fired again. */
        private long nextShotTick;

        private BarrierBullet(Invader invader, Ship ship, Direction side, Sprite stick) {
            super(invader, stick, 1);    // a die of one side: it always leaves
            this.ship = ship;
            this.side = side;
        }

        @Override
        void aim() {
            face(side);
        }

        @Override
        void tryToFire(long iterations) {
            if (iterations >= nextShotTick && shipIsOneRowAway()) {
                // Eight seconds: by then all have left the world, and the row fires together again.
                nextShotTick = iterations + 480;
                super.tryToFire(iterations);
            }
        }

        /** Whether the ship is closer to the row above or below than to any other. */
        private boolean shipIsOneRowAway() {
            double distance = Math.abs(ship.row() - invader.row());
            return Math.abs(distance - invader.spacing()) < invader.spacing() / 2;
        }
    }

    /** It goes anywhere, and fast. */
    static final class RandomBullet extends InvaderBullet {
        private RandomBullet(Invader invader, Sprite stick) {
            super(invader, stick, 8, 2, 1);
        }

        @Override
        void aim() {
            faceAtRandom();
        }
    }

    /**
     * A mine: very slow, it blinks and spins. It explodes when it hits the ship or when it is shot.
     * Each type of mine extends this one with its own way of aiming.
     */
    abstract static class Mine extends InvaderBullet {
        /** The sound of its explosion, one falling note per frame, deeper than that of the invaders. */
        private final Tune blop = new Tune(Instrument.BLOP, 80,
                Note.G.hz(4), Note.D.hz(4), Note.G.hz(3), Note.C.hz(3));

        private Mine(Invader invader, Sprite ball, Sprite explosion) {
            super(invader, ball, 16, 1, 5);
            addPiece(Part.EXPLOSION, explosion, 0, 0, EXPLOSION_FRAME_TICKS);
            setSolid(Part.EXPLOSION, false);
            showOnly();    // nothing, until it is fired
        }

        @Override
        void burst() {
            setState(State.EXPLODING);
        }

        @Override
        void enter(Entity.State next) {
            super.enter(next);
            if (next == State.EXPLODING) {
                showOnly(Part.EXPLOSION);
                setCellsPerMove(0);
            }
        }

        /** While it explodes it plays a note with each new frame. */
        @Override
        boolean step(long iterations) {
            if (state() == State.EXPLODING && stateTicks() % EXPLOSION_FRAME_TICKS == 0) {
                blop.playNext(invader.sound);
            }
            return super.step(iterations);
        }
    }

    /** A mine that drifts anywhere. */
    static final class DriftingMine extends Mine {
        private DriftingMine(Invader invader, Sprite ball, Sprite explosion) {
            super(invader, ball, explosion);
        }

        @Override
        void aim() {
            faceAtRandom();
        }
    }

    /** A mine that goes straight up or down, to the side where the ship is when it is fired. */
    static final class VerticalMine extends Mine {
        private final Ship ship;

        private VerticalMine(Invader invader, Ship ship, Sprite ball, Sprite explosion) {
            super(invader, ball, explosion);
            this.ship = ship;
        }

        @Override
        void aim() {
            face(ship.row() < row() ? Direction.N : Direction.S);
        }
    }

    /** The sign that says which level begins: it grows, stays for a moment and disappears. */
    static final class LevelSign extends Entity {
        /** The only piece of the sign. */
        private enum Part { WORDS }

        /** Its sizes, one per frame: it grows, and the last ones keep it still. */
        private static final int[] SIZES = {1, 2, 3, 4, 4, 4, 4, 4, 4, 4, 4, 4};
        private static final int SIZE_TICKS = 8;

        /** The states: it waits for the first tick, is seen, and is gone. */
        enum State implements Entity.State {
            WAITING(1), SHOWN(SIZES.length * SIZE_TICKS), GONE(0);

            private final int ticks;

            State(int ticks) {
                this.ticks = ticks;
            }

            @Override
            public int duration() {
                return ticks;
            }

            @Override
            public State nextState() {
                return this == WAITING ? SHOWN : GONE;
            }
        }

        private LevelSign(CellGrid cells, int level) {
            super(cells, 1, 0);    // it never moves
            addPiece(Part.WORDS, SpriteBuilder.level(level, SIZES), 0, 0, SIZE_TICKS);
            place(cells.columns() / 2, cells.rows() * 2 / 3);
            setState(State.WAITING);
        }

        @Override
        void enter(Entity.State next) {
            switch ((State) next) {
                case WAITING, GONE -> showOnly();    // nothing
                case SHOWN -> showOnly(Part.WORDS);
            }
        }
    }

    /** The words of the end of the game: they grow, with a sad scale going down, and stay there. */
    static final class GameOver extends Entity {
        /** The pieces: the words while they grow, one size per frame, and at their full size. */
        private enum Part { GROWING, BIG }

        /** Ticks that each size is seen, and each note lasts. */
        private static final int SIZE_TICKS = 15;

        /** The states: hidden while the game goes on, growing up to six times their size, and still. */
        enum State implements Entity.State {
            HIDDEN(0), GROWING(6 * SIZE_TICKS), BIG(0);

            private final int ticks;

            State(int ticks) {
                this.ticks = ticks;
            }

            @Override
            public int duration() {
                return ticks;
            }

            @Override
            public State nextState() {
                return BIG;
            }
        }

        /** A minor scale going down, one note per size. */
        private final Tune lament = new Tune(Instrument.TROMBONE, 200,
                Note.C.hz(5), Note.A_SHARP.hz(4), Note.G_SHARP.hz(4), Note.G.hz(4), Note.F.hz(4), Note.D_SHARP.hz(4));
        private final Sound sound;

        private GameOver(CellGrid cells, Sound sound) {
            super(cells, 1, 0);    // it never moves
            this.sound = sound;
            addPiece(Part.GROWING, SpriteBuilder.gameOver(1, 2, 3, 4, 5, 6), 0, 0, SIZE_TICKS);
            addPiece(Part.BIG, SpriteBuilder.gameOver(6), 0, 0);
            place(cells.columns() / 2, cells.rows() / 2);
            setState(State.HIDDEN);
        }

        /** The words come out, only once. */
        void show() {
            if (state() == State.HIDDEN) {
                setState(State.GROWING);
            }
        }

        @Override
        void enter(Entity.State next) {
            switch ((State) next) {
                case HIDDEN -> showOnly();    // nothing
                case GROWING -> showOnly(Part.GROWING);
                case BIG -> {
                    showOnly(Part.BIG);
                    sound.slide(Instrument.TROMBONE, Note.D.hz(4), Note.C.hz(4), 1000);    // the last sob
                }
            }
        }

        /** While the words grow, a note sounds with each new size. */
        @Override
        boolean step(long iterations) {
            if (state() == State.GROWING && stateTicks() % SIZE_TICKS == 0) {
                lament.playNext(sound);
            }
            return super.step(iterations);
        }
    }
}
