package pacman;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.prefs.Preferences;


public class Game {
    public enum State { TITLE, READY, PLAY, PAUSE, DYING, CLEAR, OVER }


    public static final int[][] DIRS = {{0, -1}, {-1, 0}, {0, 1}, {1, 0}};
    private static final double[] PHASES = {7, 20, 7, 20, 5, 20, 5, 1e9}; // scatter / chase süreleri
    private static final int[] FRUIT_POINTS = {100, 300, 500, 700, 1000};
    public static final int FRUIT_X = 10, FRUIT_Y = 11;

    public static class Floater {
        public final double x, y;
        public final String text;
        public final Color color;
        public double life = 1.2;

        Floater(double x, double y, String text, Color color) {
            this.x = x;
            this.y = y;
            this.text = text;
            this.color = color;
        }
    }

    public static class Power {
        public final PowerType type;
        public double time = 10, cooldown;
        public boolean wallChargeLeft = true;

        Power(PowerType type) {
            this.type = type;
        }
    }

    public static class Decoy {
        public final int x, y;
        public double time = 5;

        Decoy(int x, int y) {
            this.x = x;
            this.y = y;
        }
    }

    public final Maze maze = new Maze();
    public final Random random = new Random();
    public final double[] visits = new double[Maze.W * Maze.H];
    public final List<int[]> patrol = new ArrayList<>();
    public final List<Floater> floaters = new ArrayList<>();
    public final List<Ghost> ghosts = new ArrayList<>();
    public PacMan pac;

    public State state = State.TITLE;
    public double anim, clock, frightenedTime, modeTime, hunger = 100, lastEat, levelStart, messageTime;
    public int score, hiScore, lives = 3, level = 1, nextLife = 10000, pelletsLeft, eatenCount, chain, phase, combo;
    public String message = "";
    public Power power;
    public Decoy decoy;
    public double fruitTime;
    public boolean keyActive, keyDone;
    public double keyAt, keyTime;
    public int keyX, keyY;
    public boolean wallsDirty = true;
    public boolean showHeat;

    double pacSpeed, ghostSpeed, powerPelletTime;
    int learners;
    private Preferences prefs;

    public Game() {
        try {
            prefs = Preferences.userNodeForPackage(Game.class);
            hiScore = prefs.getInt("hiScore", 0);
        } catch (Exception e) {
            prefs = null;
        }
        applyLevelSettings();
        resetActors();
    }



    private void applyLevelSettings() {
        powerPelletTime = level <= 2 ? 8 : level <= 4 ? 6 : 4;
        ghostSpeed = 6.1 * (level >= 3 ? 1.1 : 1) * (1 + Math.min(level - 1, 10) * 0.01);
        pacSpeed = Math.min(7.4, 6.6 + 0.1 * (level - 1));
        learners = level >= 5 ? 2 : level >= 2 ? 1 : 0;
    }

    public void newGame() {
        score = 0;
        lives = 3;
        level = 1;
        nextLife = 10000;
        Arrays.fill(visits, 0);
        newLevel();
    }

    private void newLevel() {
        maze.reset();
        pelletsLeft = maze.countPellets();
        applyLevelSettings();
        eatenCount = 0;
        fruitTime = 0;
        levelStart = clock;
        keyAt = 15 + random.nextDouble() * 20;
        keyActive = false;
        keyDone = false;
        if (level > 1) for (int i = 0; i < visits.length; i++) visits[i] *= 0.6;
        computePatrol();
        wallsDirty = true;
        resetActors();
        ready();
    }

    private void resetActors() {
        pac = new PacMan();
        double k = Math.max(0.4, 1 - 0.1 * (level - 1));
        ghosts.clear();
        Ghost blinky = new Ghost("Blinky", PowerType.BLINKY, 10, 7, Ghost.State.ACTIVE, 0, 20, -2);
        blinky.dx = -1;
        ghosts.add(blinky);
        ghosts.add(new Ghost("Pinky", PowerType.PINKY, 10, 9, Ghost.State.HOUSE, clock + 1 * k, 0, -2));
        ghosts.add(new Ghost("Inky", PowerType.INKY, 9, 9, Ghost.State.HOUSE, clock + 4 * k, 20, 22));
        ghosts.add(new Ghost("Clyde", PowerType.CLYDE, 11, 9, Ghost.State.HOUSE, clock + 7 * k, 0, 22));

        Ghost[] learnerOrder = {ghosts.get(3), ghosts.get(2)};
        for (int i = 0; i < learners && !patrol.isEmpty(); i++) learnerOrder[i].learner = true;

        frightenedTime = 0;
        chain = 0;
        modeTime = 0;
        phase = 0;
        power = null;
        decoy = null;
        hunger = 100;
        lastEat = clock;
        combo = 0;
    }


    private void computePatrol() {
        List<double[]> hot = new ArrayList<>();
        for (int y = 0; y < Maze.H; y++)
            for (int x = 0; x < Maze.W; x++) {
                double v = visits[y * Maze.W + x];
                if (v > 0 && maze.pacOk(x, y) && y != 9) hot.add(new double[]{v, x, y});
            }
        hot.sort((a, b) -> Double.compare(b[0], a[0]));
        patrol.clear();
        for (double[] h : hot) {
            int x = (int) h[1], y = (int) h[2];
            boolean farEnough = true;
            for (int[] p : patrol)
                if (Math.abs(p[0] - x) + Math.abs(p[1] - y) < 5) farEnough = false;
            if (farEnough) patrol.add(new int[]{x, y});
            if (patrol.size() >= 4) break;
        }
    }

    private void ready() {
        state = State.READY;
        anim = 1.6;
    }



    public int multiplier() {
        return combo >= 50 ? 5 : combo >= 25 ? 3 : combo >= 10 ? 2 : 1;
    }

    public int learnerCount() {
        int n = 0;
        for (Ghost g : ghosts) if (g.learner) n++;
        return n;
    }

    void message(String text) {
        message = text;
        messageTime = 2.2;
    }

    private void addScore(int points) {
        score += points;
        if (score >= nextLife) {
            lives++;
            nextLife += 10000;
            message("+1 CAN!");
        }
        if (score > hiScore) {
            hiScore = score;
            if (prefs != null) {
                try { prefs.putInt("hiScore", hiScore); } catch (Exception ignored) { }
            }
        }
    }

    private void floatText(double x, double y, String text, Color c) {
        floaters.add(new Floater(x, y, text, c));
    }

    void visit(int x, int y) {
        visits[y * Maze.W + x]++;
    }



    void eatAt(int x, int y) {
        char c = maze.get(x, y);
        if (c != '.' && c != 'o' && c != 'b') return;
        maze.set(x, y, ' ');
        combo++;
        lastEat = clock;

        if (c == 'b') {
            int p = 50 * multiplier();
            addScore(p);
            hunger = Math.min(100, hunger + 10);
            floatText(x, y, "+" + p, PowerType.INKY.color);
            return;
        }
        pelletsLeft--;
        eatenCount++;
        if (c == '.') {
            addScore(10 * multiplier());
            hunger = Math.min(100, hunger + 6);
        } else {
            addScore(50 * multiplier());
            hunger = Math.min(100, hunger + 25);
            frighten();
        }
        if ((eatenCount == 60 || eatenCount == 140) && fruitTime <= 0) fruitTime = 10;
        if (pelletsLeft == 0) {
            state = State.CLEAR;
            anim = 2.4;
        }
    }

    private void frighten() {
        frightenedTime = powerPelletTime;
        chain = 0;
        for (Ghost g : ghosts)
            if (g.state == Ghost.State.ACTIVE) {
                g.frightened = true;
                g.dx = -g.dx;
                g.dy = -g.dy;
            }
    }

    private void givePower(PowerType type) {
        power = new Power(type);
        if (type == PowerType.CLYDE) decoy = new Decoy(pac.tileX(), pac.tileY());
        message(type.label + " gücü senin!");
    }

    private void jumpTo(int x, int y) {
        pac.x = Maze.wrapX(x);
        pac.y = y;
        pac.arrive(this);
    }

    public void usePower() {
        if (state != State.PLAY || power == null) return;
        int x = pac.tileX(), y = pac.tileY(), fx = pac.faceX, fy = pac.faceY;

        switch (power.type) {
            case PINKY -> {
                if (power.cooldown > 0) return;
                int k = 0;
                while (k < 3 && maze.pacOk(x + fx * (k + 1), y + fy * (k + 1))) {
                    k++;
                    eatAt(Maze.wrapX(x + fx * k), y + fy * k);
                }
                if (k == 0) { message("Önün kapalı"); return; }
                floatText(x, y, "ZAP", PowerType.PINKY.color);
                jumpTo(x + fx * k, y + fy * k);
                power.cooldown = 0.7;
            }
            case INKY -> {
                if (!power.wallChargeLeft) { message("The wall passage has already been used"); return; }
                int walls = 0;
                for (int k = 1; k <= 5; k++) {
                    int tx = x + fx * k, ty = y + fy * k;
                    char c = maze.get(tx, ty);
                    if (c == '#' || c == 'K') { walls++; continue; }
                    if (walls > 0 && maze.pacOk(tx, ty)) {
                        power.wallChargeLeft = false;
                        floatText(x, y, "BOO", PowerType.INKY.color);
                        jumpTo(tx, ty);
                        return;
                    }
                    break;
                }
                message("There is no wall in the way");
            }
            default -> message(power.type.label + " runs otomatically");
        }
    }



    int[] targetFor(Ghost g) {
        if (g.state == Ghost.State.LEAVE) return new int[]{10, 7};
        if (g.state == Ghost.State.EATEN) return new int[]{10, 9};
        if (decoy != null) return new int[]{decoy.x, decoy.y};

        if (g.learner && !patrol.isEmpty()) {
            int[] p = patrol.get(g.patrolIndex % patrol.size());
            if (Math.abs(g.tileX() - p[0]) + Math.abs(g.tileY() - p[1]) <= 1) {
                g.patrolIndex++;
                p = patrol.get(g.patrolIndex % patrol.size());
            }
            return p;
        }
        if (phase % 2 == 0) return new int[]{g.cornerX, g.cornerY}; // scatter

        int px = pac.tileX(), py = pac.tileY();
        switch (g.power) {
            case BLINKY: return new int[]{px, py};
            case PINKY: return new int[]{px + 4 * pac.faceX, py + 4 * pac.faceY};
            case INKY: {
                Ghost b = ghosts.get(0);
                int ax = px + 2 * pac.faceX, ay = py + 2 * pac.faceY;
                return new int[]{2 * ax - b.tileX(), 2 * ay - b.tileY()};
            }
            default:
                return Math.hypot(g.x - px, g.y - py) > 8 ? new int[]{px, py} : new int[]{g.cornerX, g.cornerY};
        }
    }


    public void setDirection(int dx, int dy) {
        if (pac == null) return;
        pac.nextDx = dx;
        pac.nextDy = dy;
        if (state == State.PLAY && (pac.dx != 0 || pac.dy != 0) && dx == -pac.dx && dy == -pac.dy) {
            pac.dx = dx;
            pac.dy = dy;
            pac.faceX = dx;
            pac.faceY = dy;
        }
    }

    public void primaryAction() {
        if (state == State.TITLE || state == State.OVER) newGame();
        else if (state == State.PAUSE) state = State.PLAY;
    }

    public void togglePause() {
        if (state == State.PLAY) state = State.PAUSE;
        else if (state == State.PAUSE) state = State.PLAY;
    }



    public void tick(double dt) {
        switch (state) {
            case PLAY -> update(dt);
            case READY, DYING, CLEAR -> {
                anim -= dt;
                if (state != State.READY) clock += dt * 0.3;
                if (anim <= 0) afterAnimation();
            }
            default -> { }
        }
        for (Floater f : floaters) f.life -= dt;
        floaters.removeIf(f -> f.life <= 0);
        if (messageTime > 0) messageTime -= dt;
    }

    private void afterAnimation() {
        switch (state) {
            case READY -> state = State.PLAY;
            case DYING -> {
                lives--;
                if (lives <= 0) state = State.OVER;
                else { resetActors(); ready(); }
            }
            case CLEAR -> { level++; newLevel(); }
            default -> { }
        }
    }

    private void update(double dt) {
        clock += dt;


        if (frightenedTime > 0) {
            frightenedTime -= dt;
            if (frightenedTime <= 0) {
                frightenedTime = 0;
                for (Ghost g : ghosts) g.frightened = false;
            }
        } else {
            modeTime += dt;
            if (modeTime >= PHASES[phase]) {
                modeTime = 0;
                phase++;
                for (Ghost g : ghosts)
                    if (g.state == Ghost.State.ACTIVE) { g.dx = -g.dx; g.dy = -g.dy; }
            }
        }

        if (power != null) {
            power.time -= dt;
            power.cooldown -= dt;
            if (power.time <= 0) { power = null; message("Güç bitti"); }
        }
        if (decoy != null) {
            decoy.time -= dt;
            if (decoy.time <= 0) decoy = null;
        }


        if (clock - lastEat > 5) hunger = Math.max(0, hunger - 12 * dt);

        double speed = pacSpeed;
        if (power != null && power.type == PowerType.BLINKY) speed *= 1.5;
        if (hunger <= 0) speed *= 0.7;
        pac.advance(this, speed * dt);
        if (state != State.PLAY) return;

        for (Ghost g : ghosts) {
            if (g.state == Ghost.State.HOUSE) {
                if (clock >= g.releaseAt) { g.state = Ghost.State.LEAVE; g.dx = g.dy = 0; }
                continue;
            }
            g.advance(this, g.speed(this) * dt);
        }


        for (Ghost g : ghosts) {
            if (g.state == Ghost.State.HOUSE || g.state == Ghost.State.EATEN) continue;
            double ddx = Math.abs(g.x - pac.x);
            ddx = Math.min(ddx, Maze.W - ddx);
            if (Math.hypot(ddx, g.y - pac.y) < 0.62) {
                if (g.frightened) {
                    g.frightened = false;
                    g.state = Ghost.State.EATEN;
                    int pts = 200 * (1 << chain);
                    chain = Math.min(chain + 1, 3);
                    addScore(pts);
                    floatText(g.x, g.y, "+" + pts, Color.WHITE);
                    givePower(g.power);
                } else if (g.state == Ghost.State.ACTIVE) {
                    state = State.DYING;
                    anim = 1.8;
                    return;
                }
            }
        }

        int px = pac.tileX(), py = pac.tileY();


        if (fruitTime > 0) {
            fruitTime -= dt;
            if (fruitTime > 0 && px == FRUIT_X && py == FRUIT_Y) {
                int v = FRUIT_POINTS[Math.min(level - 1, FRUIT_POINTS.length - 1)];
                addScore(v);
                floatText(FRUIT_X, FRUIT_Y, "+" + v, PowerType.PINKY.color);
                fruitTime = 0;
            }
        }


        if (!keyDone && !keyActive && clock - levelStart >= keyAt) spawnKey(px, py);
        if (keyActive) {
            keyTime -= dt;
            if (px == keyX && py == keyY) {
                keyActive = false;
                keyDone = true;
                addScore(500);
                floatText(keyX, keyY, "+500", new Color(0xFFD400));
                maze.unlockSecret();
                wallsDirty = true;
                message("Gizli oda açıldı! Kristalleri topla");
            } else if (keyTime <= 0) {
                keyActive = false;
                keyDone = true;
                message("Anahtar kayboldu");
            }
        }
    }

    private void spawnKey(int px, int py) {
        List<int[]> spots = new ArrayList<>();
        for (int y = 1; y < Maze.H - 1; y++)
            for (int x = 1; x < Maze.W - 1; x++)
                if (y != 9 && maze.pacOk(x, y) && Math.abs(x - px) + Math.abs(y - py) > 6) spots.add(new int[]{x, y});
        if (spots.isEmpty()) { keyDone = true; return; }
        int[] s = spots.get(random.nextInt(spots.size()));
        keyX = s[0];
        keyY = s[1];
        keyTime = 10;
        keyActive = true;
        message("Altın anahtar belirdi! 10 sn");
    }
}
