package game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import game.Sound.Instrument;
import game.Sound.Note;
import game.Sound.Tune;

/**
 * The things of this game, to be replaced when building another one: {@link Ship}, {@link Invader}
 * with its classes {@link Invader1} to {@link Invader6}, {@link Bullet}, and {@link InvaderBullet}
 * with a class for each type. Each one says how it looks, moves and sounds; what they have in common is in {@link Model}.
 *
 * <p>It is also the factory that makes them: the rules ask it for the ship and the invaders, and it gives
 * them the world where they live, the sound and their scale.
 */
final class Models {
    /** Cells of a bitmap per cell of a drawing: one leaves everything as it is drawn, two doubles it. */
    private static final int SCALE = 1;
    /** Invaders in each row; each class has its own row. */
    private static final int INVADERS_PER_ROW = 5;

    private final CellGrid cells;
    private final Sound sound;

    Models(CellGrid cells, Sound sound) {
        this.cells = cells;
        this.sound = sound;
    }

    /** The ship, with its bullets. */
    Ship ship() {
        return new Ship(cells, sound, SCALE);
    }

    /**
     * All the invaders, in their places: a row of each class, one row below another, with half an
     * invader between them.
     *
     * @param ship the one their bullets aim at
     */
    List<Invader> invaders(Ship ship) {
        List<Invader> invaders = new ArrayList<>();
        int rows = Drawings.INVADERS.length;
        int left = cells.columns() / (INVADERS_PER_ROW + 1);
        int top = cells.rows() / (rows + 1);
        for (int row = 0; row < rows; row++) {
            for (int i = 0; i < INVADERS_PER_ROW; i++) {
                Invader invader = invader(row, invaders, ship);
                int spacing = 3 * invader.radius();    // its width and half of it
                invader.place(left + i * spacing, top + row * spacing);
                invaders.add(invader);
            }
        }
        return invaders;
    }

    /**
     * An invader of one class.
     *
     * @param kind     its class, from 0, the top row; see {@link Drawings#INVADERS}
     * @param invaders the list of all of them, which turn around together
     * @param ship     the one its bullets aim at
     */
    private Invader invader(int kind, List<Invader> invaders, Ship ship) {
        return switch (kind) {
            case 0 -> new Invader1(cells, sound, invaders, ship, SCALE);
            case 1 -> new Invader2(cells, sound, invaders, SCALE);
            case 2 -> new Invader3(cells, sound, invaders, SCALE);
            case 3 -> new Invader4(cells, sound, invaders, SCALE);
            case 4 -> new Invader5(cells, sound, invaders, SCALE);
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
    static final class Ship extends Model {
        /** The pieces of the ship. */
        private enum Part { HULL, FLAME, EXPLOSION }

        /** Ticks that each frame of a piece is seen. */
        private static final int FLAME_FRAME_TICKS = 2;
        private static final int EXPLOSION_FRAME_TICKS = 10;

        /** The states of the ship: at rest, with the thruster on, or exploding. */
        enum State implements Model.State {
            NORMAL(0), THRUSTING(0),
            EXPLODING(Drawings.EXPLOSION.length * EXPLOSION_FRAME_TICKS);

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
        private static final int TICKS_PER_TURN = 6;

        /** Its bullets, whatever each one is doing. */
        final List<Bullet> bullets = new ArrayList<>();
        /** First tick when it can fire again. */
        private long nextShotTick;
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
            face(Direction.E);
            place(0, cells.rows() - 1 - radius());    // the bottom row of the screen
            setState(State.NORMAL);
            for (int i = 0; i < 5; i++) {
                bullets.add(new Bullet(this, scale));
            }
        }

        /** What the ship shows, how it goes and what it sounds on entering each state. */
        @Override
        void enter(Model.State next) {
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
            }
        }

        /** On leaving the thruster its hiss stops; on leaving the explosion the ship goes home. */
        @Override
        void exit(Model.State left) {
            if (left == State.THRUSTING) {
                sound.stop(Instrument.ENGINE);
            } else if (left == State.EXPLODING) {
                place(0, cells.rows() - 1 - radius());
            }
        }

        @Override
        boolean step(long iterations) {
            if (state() == State.THRUSTING) {
                sound.start(Instrument.ENGINE, 1500);    // on every tick: a pause silences it
            }
            return super.step(iterations);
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

        /** Turns the thruster on or off, unless the ship is exploding. */
        void thrust(boolean on) {
            if (state() != State.EXPLODING) {
                setState(on ? State.THRUSTING : State.NORMAL);
            }
        }
    }

    /**
     * A marching invader: it walks in the direction all invaders share and turns them around at
     * the edge, and when it is hit, it explodes and then is gone for good. Each
     * class of invader extends this one with its own sprite and colour.
     */
    static class Invader extends Model {
        /**
         * The march, one note per step, common to all the invaders. The notes are those of the 1978
         * arcade machine, which was a little out of tune, put in tune and one octave lower. Each one
         * lasts 67 ms, four frames of that machine.
         */
        static final Tune MARCH = new Tune(Instrument.MARCH, 67,
                Note.D.hz(1), Note.C.hz(1), Note.B.hz(0), Note.A_SHARP.hz(0));

        /** The pieces of the invader. */
        private enum Part { BODY, EXPLOSION }

        /** Ticks between one step and the next. */
        private static final int TICKS_PER_MOVE = 10;

        /** Ticks that each frame of a piece is seen: the legs change with each step. */
        private static final int BODY_FRAME_TICKS = TICKS_PER_MOVE;
        private static final int EXPLOSION_FRAME_TICKS = 10;

        /**
         * The states of an invader: on the march, exploding, and gone, when the explosion ends.
         */
        enum State implements Model.State {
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
        /** The list of all the invaders, the ones it gives the direction to when it turns. */
        private final List<Invader> invaders;
        /** Its bullets, whatever each one is doing. Each class of invader adds its own. */
        final List<InvaderBullet> bullets = new ArrayList<>();
        /** What it adds to the score of the player when it is shot down. */
        final int score;
        /**
         * The sound of its explosion, one falling note per frame. Each invader has its own, so that
         * two exploding at once do not take notes from each other.
         */
        private final Tune blop = new Tune(Instrument.BLOP, 80,
                Note.C.hz(5), Note.G.hz(4), Note.C.hz(4));
        private final Sound sound;

        private Invader(CellGrid cells, Sprite body, Sprite explosion, Sound sound, List<Invader> invaders,
                int scale, int score) {
            super(cells, TICKS_PER_MOVE, 4 * scale);
            stride = 4 * scale;
            addPiece(Part.BODY, body, 0, 0, BODY_FRAME_TICKS);
            addPiece(Part.EXPLOSION, explosion, 0, 0, EXPLOSION_FRAME_TICKS);
            this.sound = sound;
            this.invaders = invaders;
            this.score = score;
            setSolid(Part.EXPLOSION, false);
            face(Direction.E);
            setState(State.MARCH);
        }

        /** What the invader shows and how it goes on entering each state. */
        @Override
        void enter(Model.State next) {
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
         * One tick, according to its state: on the march it looks at the edge before walking, and
         * while it explodes it plays a note with each new frame. With each step it tries to fire.
         *
         * @return whether it has walked on this tick, which is when its step of the march sounds
         */
        @Override
        boolean step(long iterations) {
            switch ((State) state()) {
                case MARCH -> turnAtEdge();
                case EXPLODING -> {
                    if (stateTicks() % EXPLOSION_FRAME_TICKS == 0) {
                        blop.playNext(sound);
                    }
                }
                case GONE -> { }    // nothing
            }
            boolean walked = super.step(iterations) && state() == State.MARCH;
            if (walked) {
                for (InvaderBullet bullet : bullets) {
                    bullet.tryToFire();
                }
            }
            return walked;
        }

        /**
         * If moving on would leave the invader within one sprite of the edge, it turns around and
         * orders every invader to do the same. The order comes before anybody moves on that tick,
         * so all of them turn together.
         */
        private void turnAtEdge() {
            int margin = 2 * radius();
            double here = column();
            boolean blocked = switch (direction()) {
                case E -> here + stride > cells.columns() - margin;
                case W -> here - stride < margin;
                default -> false;
            };
            if (!blocked) {
                return;
            }
            Direction turned = direction().opposite();
            for (Invader invader : invaders) {
                invader.face(turned);
            }
        }
    }

    /** The horned invader, in yellow. Its bullet is an {@link InvaderBullet1}. */
    static final class Invader1 extends Invader {
        private Invader1(CellGrid cells, Sound sound, List<Invader> invaders, Ship ship, int scale) {
            super(cells, SpriteBuilder.invader(0, scale), SpriteBuilder.explosion(0, scale), sound, invaders,
                    scale, 10);
            bullets.add(new InvaderBullet1(this, ship, SpriteBuilder.invaderBullet(0, scale)));
        }
    }

    /** The long-armed invader, in orange. */
    static final class Invader2 extends Invader {
        private Invader2(CellGrid cells, Sound sound, List<Invader> invaders, int scale) {
            super(cells, SpriteBuilder.invader(1, scale), SpriteBuilder.explosion(1, scale), sound, invaders,
                    scale, 10);
        }
    }

    /** The dancing invader, in magenta. */
    static final class Invader3 extends Invader {
        private Invader3(CellGrid cells, Sound sound, List<Invader> invaders, int scale) {
            super(cells, SpriteBuilder.invader(2, scale), SpriteBuilder.explosion(2, scale), sound, invaders,
                    scale, 10);
        }
    }

    /** The crab invader, in light sky blue. */
    static final class Invader4 extends Invader {
        private Invader4(CellGrid cells, Sound sound, List<Invader> invaders, int scale) {
            super(cells, SpriteBuilder.invader(3, scale), SpriteBuilder.explosion(3, scale), sound, invaders,
                    scale, 10);
        }
    }

    /** The one-eyed walker invader, in lime. */
    static final class Invader5 extends Invader {
        private Invader5(CellGrid cells, Sound sound, List<Invader> invaders, int scale) {
            super(cells, SpriteBuilder.invader(4, scale), SpriteBuilder.explosion(4, scale), sound, invaders,
                    scale, 10);
        }
    }

    /** The runner invader, in red. */
    static final class Invader6 extends Invader {
        private Invader6(CellGrid cells, Sound sound, List<Invader> invaders, int scale) {
            super(cells, SpriteBuilder.invader(5, scale), SpriteBuilder.explosion(5, scale), sound, invaders,
                    scale, 10);
        }
    }

    /**
     * A bullet of the ship: a stick that flies almost straight, faster than the ship. It is never
     * destroyed: when it hits something or leaves the world it reloads, and it can be fired again.
     */
    static final class Bullet extends Model {
        /** The only piece of the bullet. */
        private enum Part { STICK }

        /** The states of a bullet: waiting in the ship, in flight, or reloading for a second. */
        enum State implements Model.State {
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
        void enter(Model.State next) {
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
         * It starts where the ship ends, going forwards. Near an edge that may be past it, and so on
         * the other side of the world.
         */
        private void leaveFromNose() {
            face(ship.direction());
            int distance = ship.radius() + radius();
            place(Math.floorMod(ship.columnAhead(distance), cells.columns()),
                    Math.floorMod(ship.rowAhead(distance), cells.rows()));
        }

        /** A bullet that leaves the world reloads. */
        @Override
        boolean step(long iterations) {
            boolean moved = super.step(iterations);
            if (hasCrossedEdge()) {
                setState(State.RELOADING);
            }
            return moved;
        }
    }

    /**
     * A bullet of an invader: thicker and slower than those of the ship, and it only flies in the
     * eight directions. The invader tries to fire it with each step, and a die decides whether it
     * leaves. When it hits the ship or leaves the world, it can be fired again. Each type of bullet
     * extends this one with its own die and its own way of aiming.
     */
    abstract static class InvaderBullet extends Model {
        /** The only piece of the bullet. */
        private enum Part { STICK }

        /** The states of the bullet: waiting in the invader, or in flight. */
        enum State implements Model.State {
            READY, FLYING;

            /** Both last until something happens. */
            @Override
            public int duration() {
                return 0;
            }

            @Override
            public State nextState() {
                return READY;
            }
        }

        /** The invader that fires it. */
        private final Invader invader;
        /** The die has this many sides, and the bullet leaves with only one of them. */
        private final int dieSides;
        private final Random random = new Random();

        private InvaderBullet(Invader invader, Sprite stick, int dieSides) {
            super(invader.cells, 2, 0);    // it moves only once it is fired
            this.invader = invader;
            this.dieSides = dieSides;
            addPiece(Part.STICK, stick, 0, 0);
            setState(State.READY);
        }

        /** Tells the pilot where to go, when the bullet has just left the invader. */
        abstract void aim();

        /** Rolls the die, if the bullet is ready, and fires it when the lucky side comes up. */
        void tryToFire() {
            if (state() == State.READY && random.nextInt(dieSides) == 0) {
                setState(State.FLYING);
            }
        }

        /** Only in flight is it seen, and only what is seen collides. */
        @Override
        void enter(Model.State next) {
            switch ((State) next) {
                case READY -> {
                    showOnly();    // nothing
                    setCellsPerMove(0);
                }
                case FLYING -> {
                    showOnly(Part.STICK);
                    setCellsPerMove(2);
                    place(invader.paintedColumn(), invader.paintedRow());
                    aim();
                    pilot.turnAtOnce();
                }
            }
        }

        /** A bullet that leaves the world can be fired again. */
        @Override
        boolean step(long iterations) {
            boolean moved = super.step(iterations);
            if (hasCrossedEdge()) {
                setState(State.READY);
            }
            return moved;
        }
    }

    /** It aims at the place where the ship is when it is fired, and never turns. One in eight leaves. */
    static final class InvaderBullet1 extends InvaderBullet {
        private final Ship ship;

        private InvaderBullet1(Invader invader, Ship ship, Sprite stick) {
            super(invader, stick, 8);
            this.ship = ship;
        }

        @Override
        void aim() {
            pilot.aimAt(ship.paintedColumn(), ship.paintedRow());
        }
    }
}
