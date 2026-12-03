package pacman;


public class PacMan extends Entity {

    public int nextDx = -1, nextDy = 0;

    public int faceX = -1, faceY = 0;

    public PacMan() {
        x = 10;
        y = 15;
        dx = -1;
    }

    @Override
    protected void arrive(Game game) {
        game.visit(tileX(), tileY());
        game.eatAt(tileX(), tileY());
    }

    @Override
    protected void decide(Game game) {
        Maze m = game.maze;
        int cx = tileX(), cy = tileY();
        if ((nextDx != 0 || nextDy != 0) && m.pacOk(cx + nextDx, cy + nextDy)) {
            dx = nextDx;
            dy = nextDy;
        } else if (!m.pacOk(cx + dx, cy + dy)) {
            if (dx != 0 || dy != 0) game.combo = 0;
            dx = 0;
            dy = 0;
        }
        if (dx != 0 || dy != 0) {
            faceX = dx;
            faceY = dy;
        }
    }
}
