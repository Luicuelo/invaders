# Game

A minimal framework for simple 2D games in JavaFX: a world of cells, with walls or with its edges joined,
painted onto a canvas, sprites and images stamped over it, and sound effects
from audio files or synthesized on the fly.

Out of the box it shows a small ship that hunts rows of invaders, six of each of
six classes, one class to a row, with `Start` / `Pause` / `Iteration` / `Reset`
controls (`Start` goes full screen and `Pause` leaves it); `Enter` presses `Start` and `Esc` presses `Reset`. With the `Keyboard` switch on, `A` and `D`, or the left and right arrows, turn the ship instead of the mouse, and
the bullets go where it looks. The ship follows the mouse, `W` or the up arrow thrusts while there is fuel, and a mouse
button or the space bar fires a bullet that follows the mouse too, but turns so
little that it soon leaves the world. There are five bullets, and each comes back a second after
it hits an invader or leaves the world. The
invaders march together in the direction all of them share: one about to get
within a sprite of an edge turns them all around and one step down, or up once they
have reached the bottom, and the fewer are left the faster they go; the fewer columns are left,
the more room they have to march. Shot down, one explodes and vanishes until the next level:
it adds 10, 15 or 20 to the score, the more the harder it is, and crashing into one costs one of the three lives and makes
the ship explode too, until it comes back to where it started, with a shield that protects it for a second. The invaders fire too,
and each hit costs a life. From the top row to the bottom one: slow mines straight
up or down, to the side of the ship; a barrier, the whole row to both sides at once when the
ship is one row away; fast bullets in any direction; bullets towards the ship; another
barrier; and slow mines in any direction. The mines explode when shot.
The thruster burns its fuel in three seconds and recovers it in six; touching one of the tanks in
the corners fills it up at once and shields the ship for a second, and the tank is then empty for six seconds.
When a bullet comes near, an invader is covered by a shield that the invader above gives
it with a ray, or the one below if the ship is higher: each one has a few, which reload, so it pays
to shoot first the row farthest from the ship. When none is left a new level begins, with one more
shield for each invader: from two in the first one up to five. Every 500 points give one
more life. With the last one comes the GAME OVER. Everything else — the
simulation, the sprites, the sounds — is meant to be replaced when you build your
own game.

There is no build tool: the project is compiled with plain `javac` and run with
`java`, pointing `--module-path` at a local JavaFX SDK.

## How it works

All painting happens inside `CellGrid`; nothing is drawn on the canvas directly.

1. `CellGrid` owns a background layer of palette indices (0–255) and a
   picture with one colour per cell. Its `Wrap` says which edges are joined, so that anything
   stamped over one of them appears on the opposite side: `NONE`, four walls, as in this game; `EW`, right with
   left; or `ALL`, also top with bottom.
2. Each picture is built in layers: `Simulation.paint()` calls `Entities.paint()`,
   which goes through the entities in the order of its enum `Layer`, and
   each `Entity.paint()` stamps its sprites (`stamp`) into the grid's stamped
   layer; `CellGrid.paint()` then mixes that layer over the background into the
   picture, and `Simulation.paintImages()` stamps the images over it by alpha.
3. `WorldRenderer` copies the picture to a `WritableImage` of one pixel per cell
   and draws it on the `Canvas`, magnified without smoothing: it is the only one that knows of pixels. `Game` owns it and the
   `Simulation`, and neither knows the other: on each pulse it calls
   `simulation.paint()` and then `renderer.show(cells)`.
4. `Simulation` is the replaceable part: `step()` advances the simulation, and
   `FrameTimer` keeps it at 60 ticks per second regardless of the screen
   refresh rate (0, 1 or several ticks per pulse, capped at four).

## The pieces

| Class | What it does |
|-------|--------------|
| `Game` | JavaFX application: window, toolbar, animation loop; it makes the world and keeps the keyboard and the mouse up to date for the rules; in keyboard mode it moves the mouse with the keys |
| `Keyboard` | The keys held down right now; the shell translates the toolkit's keys into its own |
| `Mouse` | The cell where the mouse is and whether a button is held down |
| `WorldRenderer` | Shows the picture of a `CellGrid` on the canvas, each cell as a square block |
| `Shapes` | Points, lines, rectangles and circles over the background of a `CellGrid`; this game does not use them |
| `CellGrid` | Background and stamped layers, the picture they make, sprite and image stamps, and which edges are joined (`Wrap`) |
| `Simulation` | The rules of the game, replaceable: `step()`, `paint()` |
| `Background` | The stars behind the game, in the background layer: they go the opposite way to the ship |
| `Scoreboard` | Score, lives, fuel and bullets left, stamped over the world with sprites |
| `Entity` | An entity of the world: an anchor, a direction, a speed and some pieces, each one a sprite with its relative position, the ticks of each frame and whether it is seen; a state machine of its own (`setState()` changes the state, and `enter()` and `exit()` say what happens on entering it and on leaving it); `step()` moves it when it is its turn, `paint()` paints it and `onCollision()` and `onNear()` tell it what to do when it touches others or has them near |
| `EntityPilot` | Takes an entity to what it wants: it keeps the heading and the speed to reach, and brings the real ones closer, the heading at each turn and the speed at each move. It moves the entity only in the eight main directions, in the sixteen, or at any angle |
| `Entities` | The factory of the entities of this game: `ship()` makes the ship with its bullets and `invaders()` all the invaders, which `lineUp()` puts in their rows at the start of each level, each one at the scale `SCALE`. It keeps what it makes in layers, and `paint()` paints them in the order of the enum `Layer` |
| `Entities.Ship`, `Entities.Invader1`…`Entities.Invader6`, `Entities.Bullet`, `Entities.AimedBullet`, `Entities.BarrierBullet`, `Entities.RandomBullet`, `Entities.DriftingMine`, `Entities.VerticalMine` | The entities of this game: each one extends `Entity` with its pieces, named in an enum, its states, and what only it can do: thrust, fire... Each invader class extends `Entities.Invader`, which marches in the direction all of them share and turns them all around at the edge, with its own sprite and colour. Each type of invader bullet extends `Entities.InvaderBullet`, with its own odds of being fired, its own way of aiming and, if it is not the normal one, its own speed; the mines share `Entities.Mine` |
| `Entities.FuelTank` | A tank in a corner that fills up the ship when touched, and then is empty for a while |
| `Entities.LevelSign` | The sign with the number of the level that begins |
| `Entities.GameOver` | The words of the end, which grow while a sad scale goes down |
| `Entities.ShipShield` | The shield that covers the ship for a second when it appears and when it refuels |
| `Entities.Shield` | A shield of an invader, given by the one above or below, the one away from the ship: it rises when a bullet of the ship is near, stops it and reloads: a counter says how many times it can still rise |
| `Sprite` | A picture of one or more frames (stills of its animation), stored as bitmaps: one per frame and direction, and a colour per frame. It never changes, so several entities can share it |
| `Drawings` | The game's pictures as text: `#` is the contour and the other marks are fills with their intensity (`*` 75%, `X` 50%, `x` 25%, `.` 15%) |
| `SpriteBuilder` | Turns the drawings into sprites; see [How a sprite is turned](#how-a-sprite-is-turned) |
| `Palette` | Named colours as packed RGB, shared by the rules and the picture, no JavaFX dependency |
| `Direction` | The sixteen directions, with turns and opposites |
| `Images` | Loads images from the classpath; a missing file answers `null`, never throws. Also mirrors, quarter-turn rotations and region copies, as plain pixel loops. Its `CellImage` holds one and stamps it on the grid, one pixel per cell |
| `Sound` | The audio contract the rules see: clips, notes, `SILENT` |
| `Sound.Instrument` | How a sound is: one of the four waves of the SID and its envelope (attack, decay, sustain, release) |
| `Sound.Note` | The twelve notes and their frequency in each octave: `Note.A.hz(4)` is 440 Hz |
| `Sound.Tune` | Notes for one instrument, played one at each call, over and over: the march of the invaders |
| `Synthesizer` | Plays instruments on an emulated SID, the sound chip of the Commodore 64, with three voices at the same time |
| `GameSound` | Implements `Sound`: plays the audio files from `/game/sounds/` through JavaFX, and leaves the instruments to `Synthesizer` |
| `resid` (package) | reSID, the emulator of the SID; see [Credits](#credits) |

## How a sprite is turned

A drawing has few cells, so turning it cell by cell would look rough.
`SpriteBuilder` turns it on a finer canvas and then comes back to cells:

1. **Rotate.** The canvas has 4 × 4 points per cell. For every point, the turn is
   undone to find which cell of the drawing was there, and the point takes its
   intensity. Going backwards, from the result to the drawing, leaves no gaps:
   every point asks, so every point gets an answer.
2. **Shrink.** The 16 points of each cell vote its intensity. If most of them are
   empty, the cell is background, with a faint trace that softens the edge.
   Otherwise the most voted intensity wins, and the points of the contour count
   twice so that the outline stays closed.
3. **Magnify.** Each cell is repeated `scale` times across and down.

Bitmaps are built once, when the sprite is created; painting only copies them.

## Requirements

- JDK 17 or newer (`javac` and `java` must be 17+; check with `java -version`)
- JavaFX SDK 21.0.8, from <https://openjfx.io> — only its `lib` folder is needed
- No Maven, Gradle or other build tool

The examples use `path\to\javafx-sdk-21.0.8\lib` (Windows) and
`/path/to/javafx-sdk-21.0.8/lib` (Linux) as placeholders: replace them with the
`lib` folder of your own JavaFX SDK installation. Keep the quotes around the path
if it contains spaces.

If `javac -version` reports an older release, prepend your JDK 17+ `bin` folder to
`PATH` (`$env:JAVA_HOME` on Windows, `$JAVA_HOME` on Linux) or call the compiler by
its full path.

## Compile

Windows (PowerShell):

```powershell
javac -d build --module-path "path\to\javafx-sdk-21.0.8\lib" --add-modules javafx.controls,javafx.graphics,javafx.media src\game\*.java src\resid\*.java
Copy-Item -Recurse src\game\sounds build\game\sounds
Copy-Item src\game\game.css build\game
```

Linux (bash):

```bash
javac -d build --module-path "/path/to/javafx-sdk-21.0.8/lib" --add-modules javafx.controls,javafx.graphics,javafx.media src/game/*.java src/resid/*.java
cp -r src/game/sounds build/game/
cp src/game/game.css build/game/
```

The classes are written to `build/`. `javac` does not copy resources, so the
`sounds` folder and `game.css`, the look of the toolbar, are copied next to the
classes: the game reads them from the classpath. Put your own images in `src/game/images/` and copy that folder
the same way.

## Run

Windows (PowerShell):

```powershell
java --module-path "path\to\javafx-sdk-21.0.8\lib" --add-modules javafx.controls,javafx.graphics,javafx.media -cp build game.Game
```

Linux (bash):

```bash
java --module-path "/path/to/javafx-sdk-21.0.8/lib" --add-modules javafx.controls,javafx.graphics,javafx.media -cp build game.Game
```

Named parameters are appended after the main class:

| Parameter     | Default | Meaning                    |
|---------------|---------|----------------------------|
| `--width`     | 1200    | canvas width in pixels     |
| `--height`    | 900     | canvas height in pixels    |
| `--cell-size` | 3       | size of one cell in pixels |

```bash
java --module-path "/path/to/javafx-sdk-21.0.8/lib" --add-modules javafx.controls,javafx.graphics,javafx.media -cp build game.Game --width=1024 --height=768 --cell-size=4
```

Frames that would need more than 128 MB of pixels fall back to the default
1200 × 900 canvas, and invalid values fall back to their defaults with a message on
standard error. A width or height that is not a multiple of the cell size is cut
down to the closest multiple below it; a width or height below 3 pixels is invalid.

## Project layout

```
src/
    game/
        Game.java          JavaFX application: window, toolbar, animation loop
        Keyboard.java      keys held down right now
        Mouse.java         where the mouse is, and its button
        WorldRenderer.java shows the picture on the canvas, magnified
        Shapes.java        lines, rectangles and circles over the background
        CellGrid.java      background, stamps, picture, joined edges
        Simulation.java    the rules, replaceable (a ship that hunts rows of invaders)
        Background.java    stars that go the opposite way to the ship
        Scoreboard.java    score, lives, fuel and bullets left
        Entity.java        an entity: sprites, position, heading, speed, states, collisions
        EntityPilot.java   takes an entity, little by little, to the heading and speed it wants
        Entities.java      the entities of this game: the ship, the invaders and their bullets
        Sprite.java        frames, bitmaps per direction, colour per frame
        Drawings.java      the game's pictures, drawn as text
        SpriteBuilder.java turns the drawings into sprites
        Palette.java       named colours, no JavaFX dependency
        Direction.java     the sixteen directions
        Images.java        image loading, mirrors, rotations, region copies
        Sound.java         the audio contract, with its instruments, notes and tunes
        Synthesizer.java   plays the instruments on the SID
        GameSound.java     audio files through JavaFX, the rest to Synthesizer
        game.css           look of the toolbar
        sounds/            audio files (.wav)
    resid/                 emulator of the SID chip, unchanged
build/                     compiled classes and resources (generated, not versioned)
```

## Building your own game

- Replace `Simulation`: `step(iterations)` advances the simulation,
  `paint()` paints what the world should show into the grid. The animation loop
  of `Game` calls them.
- Draw pictures as text in `Drawings` and add a method to `SpriteBuilder` that
  returns them ready to stamp, as `hull(scale)` and `invader(kind, scale)` do:
  call `spriteOf` with one drawing and one colour per frame, and the number of
  directions: 8, 4, or 1 for a picture that never turns.
- Write a class that extends `Entity`, in `Entities`, for each visible thing, and a
  method of `Entities` that makes it and puts it in its `Layer`, which says what it is painted over: how often and how
  much it moves, `ticksPerMove` and `cellsPerMove`, how often and how much it
  turns, `ticksPerTurn` (1 unless given) and `degreesPerTurn` (22.5 unless given). `addPiece(name, sprite, x, y, frameTicks)` gives it each
  of its sprites, at a position relative to its anchor, with the ticks that each frame
  is seen, and the name, a value of an
  enum of its own, is how the other methods call that piece. The rules say
  what the entity wants to its `pilot`: `aimAt()` to go to a cell and `setTargetTicksPerMove()`
  for its speed. An entity moves only in the eight main directions unless its pilot is told
  `allowSixteenDirections()`, as the ship, or `allowAnyAngle()`, as its bullets. Call `step()` on every tick: the entity turns, moves
  and changes speed when it is time for it, and answers whether it moved.
  The faster it goes, the further ahead of its anchor it is painted. `place()` sets
  its position at once, `face()` its direction and `showOnly()` its visible pieces.
  Each entity has an enum of states, each lasting so many ticks, 0 for ever, and
  `nextState()` is the one it goes into when a state lasts out. `setState()`
  changes the state, and `enter()` and `exit()` say what the entity does on entering a
  state and on leaving it, as the explosion of the ship and the invaders does; what
  it does on each tick goes in its `step()`. `onCollision(entities, action)` makes
  it look, at the end of every step, whether it touches any entity of a list, and do
  something with it: rectangles first, then cell by cell. `onNear(entities, distance, action)` does
  the same with those that are close, and `Entity.onCollision(ones, others, action)` sets one rule for a whole list. `setSolid()` leaves a
  piece out, such as a flame. The animations start with the
  state: one that lasts as long as its frames, like an explosion, shows them once. `Entity.paint()` stamps
  every shown piece in the bitmap of its direction, its relative position
  turned with the entity.
- Choose which edges of the world are joined where `Game` makes the `CellGrid`: `Wrap.NONE`, `EW` or `ALL`.
- Load PNGs with `Images.load`, wrap them in `Images.CellImage` and stamp them with
  its `stamp`, inside `Simulation.paintImages()`; derive variants with its other methods (mirrors, rotations, region copies).
- Play sounds from the rules through the `Sound` field: `play("file.wav")` for an
  audio file, `play(instrument, hz, ms)` for a note, with `Note` to name it,
  `slide(instrument, fromHz, toHz, ms)` for one that changes pitch, and `start(instrument, hz)`
  / `stop(instrument)` for one that lasts. Pass `Sound.SILENT` to run without
  audio.
- Make a new sound by adding a line to `Sound.Instrument`: a wave and four numbers from
  0 to 15.
- Add colours to `Palette` and use their indices in the background and the
  drawing helpers.
- Adjust `TICK_NANOS` in `Game.FrameTimer` to change the simulation speed.

## Credits

The sound chip is **reSID**, an emulator of the MOS 6581 SID of the Commodore 64,
written by Dag Lem and ported to Java by Ken Händel, with work by Antti Lankila.
It is the `resid` package of [JaC64](https://github.com/catseye/JaC64), included
here unchanged in `src/resid`.

## License

Copyright (C) 2026 Luicuelo

This program is free software; you can redistribute it and/or modify it under the
terms of the GNU General Public License as published by the Free Software
Foundation; either version 2 of the License, or (at your option) any later
version. It comes without any warranty. See [LICENSE](LICENSE).

reSID is copyright (C) 1999-2004 Dag Lem, under the same license.