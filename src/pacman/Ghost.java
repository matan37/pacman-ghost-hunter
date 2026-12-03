package pacman;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;


public class Ghost extends Entity {
    public enum State { HOUSE, LEAVE, ACTIVE, EATEN }

    public final String name;
    public final PowerType power;
    public final Color color;
    public final int cornerX, cornerY;

    public State state;
    public double releaseAt;
    public boolean frightened;
    public boolean learner;
    public int patrolIndex;

    public Ghost(String name, PowerType power, int x, int y, State state,
                 double releaseAt, int cornerX, int cornerY) {
        this.name = name;
        this.power = power;
        this.color = power.color;
        this.x = x;
        this.y = y;
        this.state = state;
        this.releaseAt = releaseAt;
        this.cornerX = cornerX;
        this.cornerY = cornerY;
    }

    public boolean canEnter(Maze m, int tx, int ty) {
        char c = m.get(tx, ty);
        if (c == '#' || c == 'X' || c == 'K') return false;
        if (c == '-') return state == State.LEAVE || state == State.EATEN;
        if (c == 'G') return state != State.ACTIVE;
        return true;
    }

    @Override
    protected void arrive(Game game) {
        if (state == State.LEAVE && tileX() == 10 && tileY() == 7) {
            state = State.ACTIVE;
        } else if (state == State.EATEN && tileX() == 10 && tileY() == 9) {
            state = State.LEAVE;
            frightened = false;
        }
    }

    @Override
    protected void decide(Game game) {
        int cx = tileX(), cy = tileY();
        List<int[]> options = new ArrayList<>();
        for (int[] d : Game.DIRS)
            if (canEnter(game.maze, cx + d[0], cy + d[1])) options.add(d);
        if (options.isEmpty()) {
            dx = dy = 0;
            return;
        }


        List<int[]> choices = new ArrayList<>();
        for (int[] d : options)
            if (!(d[0] == -dx && d[1] == -dy)) choices.add(d);
        if (choices.isEmpty()) choices = options;

        if (frightened) {
            int[] r = choices.get(game.random.nextInt(choices.size()));
            dx = r[0];
            dy = r[1];
            return;
        }

        int[] target = game.targetFor(this);
        int[] best = choices.get(0);
        double bestDist = Double.MAX_VALUE;
        for (int[] d : choices) {
            double ddx = cx + d[0] - target[0], ddy = cy + d[1] - target[1];
            double dist = ddx * ddx + ddy * ddy;
            if (dist < bestDist) {
                bestDist = dist;
                best = d;
            }
        }
        dx = best[0];
        dy = best[1];
    }

    public double speed(Game game) {
        if (state == State.EATEN) return 12;
        if (state == State.LEAVE) return 3.6;
        double s = game.ghostSpeed;
        if (frightened) s *= 0.58;
        if (Math.round(y) == 9 && (x <= 4.5 || x >= 15.5)) s *= 0.55;
        return s;
    }
}
