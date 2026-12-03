package pacman;


public abstract class Entity {
    public double x, y;
    public int dx, dy;


    protected abstract void arrive(Game game);


    protected abstract void decide(Game game);

    public int tileX() {
        return Maze.wrapX((int) Math.round(x));
    }

    public int tileY() {
        return (int) Math.round(y);
    }


    public void advance(Game game, double dist) {
        for (int k = 0; k < 8 && dist > 1e-7; k++) {
            if (dx == 0 && dy == 0) {
                decide(game);
                if (dx == 0 && dy == 0) return;
            }
            boolean horizontal = dx != 0;
            int d = horizontal ? dx : dy;
            double p = horizontal ? x : y;
            double target = d > 0 ? Math.floor(p + 1e-6) + 1 : Math.ceil(p - 1e-6) - 1;
            double remaining = Math.abs(target - p);

            if (dist < remaining) {
                if (horizontal) x = p + d * dist; else y = p + d * dist;
                return;
            }
            if (horizontal) x = target; else y = target;
            dist -= remaining;


            if (x < 0) x = Maze.W - 1;
            else if (x > Maze.W - 1) x = 0;

            arrive(game);
            decide(game);
        }
    }
}
