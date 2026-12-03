# Pac-Man: Ghost Hunter

My take on Pac-Man, written in plain Java with Swing (no external libraries). The basic game is the one you know, but I added a few mechanics to make it play a bit differently. The main one: when you eat a frightened ghost, you steal its ability for 10 seconds.

There's also a browser version of the same game in `web/index.html`. Just open it in a browser.

## Running it

You need Java 17 or newer.

```
javac -encoding UTF-8 -d out src/pacman/*.java
java -cp out pacman.Main
```

Or open the folder in IntelliJ, mark `src` as Sources Root and run `Main`.

## Controls

| Key | Action |
|---|---|
| Arrows / WASD | Move |
| Space | Use stolen power |
| P / Esc | Pause |
| Enter | Start / continue |
| H | Toggle heat map |

## What's different

**Stealing powers.** Each ghost gives you something different when you eat it:

- Blinky: you move 50% faster
- Pinky: press Space to dash up to 3 tiles forward
- Inky: press Space to phase through the wall in front of you (once)
- Clyde: leaves a fake Pac-Man behind, and the ghosts chase it for 5 seconds

**Hunger.** If you don't eat anything for 5 seconds, the hunger bar starts draining. When it hits zero you slow down by 30% until you eat again. This stops you from just camping in a corner.

**Combos.** Eating pellets back to back builds a multiplier (x2 at 10, x3 at 25, x5 at 50). Running into a wall resets it.

**Ghosts that learn.** The game keeps track of which corridors you use the most. From level 2, one ghost patrols your favorite spots instead of chasing you normally. From level 5, two ghosts do it. Press H to see the heat map and the patrol points.

**Golden key.** Once per level, a key shows up somewhere random for 10 seconds. Grab it for 500 points, and the locked blocks at the bottom of the maze turn into bonus gems.

Other things: fruit, ghosts getting faster each level, power pellets lasting less each level, an extra life every 10,000 points, and a saved high score.

## Code structure

```
src/pacman/
  Main.java       opens the window
  Game.java       game state and all the rules
  GamePanel.java  rendering, keyboard input, game loop
  Maze.java       the grid and tile checks
  Entity.java     base class for anything that moves on the grid
  PacMan.java     the player
  Ghost.java      ghost AI
  PowerType.java  the four stealable powers
```

A few notes:

- `Game` doesn't depend on Swing at all, so the logic can run (and be tested) without a window.
- Movement is grid based. Characters only change direction at the center of a tile, which keeps turning and collisions simple.
- Ghost AI uses the classic target tile approach. At every intersection a ghost picks the neighbor closest to its target, and the target depends on the mode (scatter, chase, frightened) and on which ghost it is.
- The learning ghosts read from a `visits` array that counts how often you stepped on each tile. The hottest tiles that are far enough from each other become patrol points. The counts fade a bit between levels, so changing your route actually helps.
