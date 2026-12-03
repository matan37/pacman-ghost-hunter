package pacman;

import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.geom.*;
import java.awt.image.BufferedImage;


public class GamePanel extends JPanel {
    private static final int SIDE = 300;
    private static final Color BG = new Color(0x0D0A1F);
    private static final Color BOARD_BG = new Color(0x05040C);
    private static final Color CARD = new Color(0x181236);
    private static final Color LINE = new Color(0x30286A);
    private static final Color INK = new Color(0xF3EFFF);
    private static final Color MUTED = new Color(0xAAA3D2);
    private static final Color YELLOW = new Color(0xFFD400);
    private static final Color CYAN = new Color(0x3FE0FF);
    private static final Color GREEN = new Color(0x6BD36B);
    private static final Color ORANGE = new Color(0xFFA23B);
    private static final Color RED = new Color(0xFF3B3B);

    private final Game game;
    private BufferedImage wallImage;
    private int tile = 30;
    private long lastNanos = System.nanoTime();

    public GamePanel(Game game) {
        this.game = game;
        setPreferredSize(new Dimension(Maze.W * tile + SIDE, Maze.H * tile));
        setBackground(BG);
        setFocusable(true);
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                handleKey(e.getKeyCode());
            }
        });
    }

    public void start() {
        new Timer(16, e -> {
            long now = System.nanoTime();
            double dt = Math.min(0.05, (now - lastNanos) / 1e9);
            lastNanos = now;
            game.tick(dt);
            repaint();
        }).start();
    }

    private void handleKey(int code) {
        switch (code) {
            case KeyEvent.VK_UP, KeyEvent.VK_W -> game.setDirection(0, -1);
            case KeyEvent.VK_DOWN, KeyEvent.VK_S -> game.setDirection(0, 1);
            case KeyEvent.VK_LEFT, KeyEvent.VK_A -> game.setDirection(-1, 0);
            case KeyEvent.VK_RIGHT, KeyEvent.VK_D -> game.setDirection(1, 0);
            case KeyEvent.VK_SPACE -> game.usePower();
            case KeyEvent.VK_P, KeyEvent.VK_ESCAPE -> game.togglePause();
            case KeyEvent.VK_ENTER -> game.primaryAction();
            case KeyEvent.VK_H -> game.showHeat = !game.showHeat;
            default -> { }
        }
    }



    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int newTile = Math.max(16, Math.min((getWidth() - SIDE) / Maze.W, getHeight() / Maze.H));
        if (newTile != tile) { tile = newTile; game.wallsDirty = true; }
        int boardPx = tile * Maze.W;

        drawBoard(g, boardPx);
        drawSidePanel(g, boardPx);
        g.dispose();
    }

    private void drawBoard(Graphics2D g, int boardPx) {
        g.setColor(BOARD_BG);
        g.fillRect(0, 0, boardPx, boardPx);
        if (game.wallsDirty || wallImage == null) buildWalls(boardPx);

        Graphics2D t = (Graphics2D) g.create();
        t.clipRect(0, 0, boardPx, boardPx);
        t.scale(tile, tile);

        if (game.showHeat) drawHeatmap(t);

        boolean flash = game.state == Game.State.CLEAR && ((int) (game.anim * 6)) % 2 == 1;
        Graphics2D w = (Graphics2D) g.create();
        if (flash) w.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.25f));
        w.drawImage(wallImage, 0, 0, null);
        w.dispose();

        drawItems(t);
        if (game.decoy != null) {
            double s = Math.sin(game.clock * 8);
            drawPac(t, game.decoy.x, game.decoy.y, -1, 0, 0.15 + 0.1 * Math.sin(game.clock * 10), ORANGE, (float) (0.45 + 0.2 * s));
        }
        if (game.state != Game.State.DYING) for (Ghost gh : game.ghosts) drawGhost(t, gh);
        drawPlayer(t);
        t.dispose();

        drawFloaters(g);
        drawOverlay(g, boardPx);
    }

    private void buildWalls(int boardPx) {
        wallImage = new BufferedImage(boardPx, boardPx, BufferedImage.TYPE_INT_ARGB);
        Graphics2D w = wallImage.createGraphics();
        w.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        w.scale(tile, tile);
        Maze m = game.maze;

        double[][] passes = {{0.5, 0x1D2BB8}, {0.36, 0x3348FF}, {0.1, 0x9AA6FF}};
        for (double[] pass : passes) {
            double lw = pass[0];
            w.setColor(new Color((int) pass[1]));
            w.setStroke(new BasicStroke((float) lw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int y = 0; y < Maze.H; y++)
                for (int x = 0; x < Maze.W; x++) {
                    if (!m.isWall(x, y)) continue;
                    w.fill(new Ellipse2D.Double(x + 0.5 - lw / 2, y + 0.5 - lw / 2, lw, lw));
                    if (m.isWall(x + 1, y)) w.draw(new Line2D.Double(x + 0.5, y + 0.5, x + 1.5, y + 0.5));
                    if (m.isWall(x, y + 1)) w.draw(new Line2D.Double(x + 0.5, y + 0.5, x + 0.5, y + 1.5));
                }
        }
        float[] dash = {0.15f, 0.12f};
        for (int y = 0; y < Maze.H; y++)
            for (int x = 0; x < Maze.W; x++) {
                char c = m.get(x, y);
                if (c == '-') {
                    w.setColor(PowerType.PINKY.color);
                    w.fill(new Rectangle2D.Double(x, y + 0.4, 1, 0.2));
                } else if (c == 'K') {
                    w.setColor(new Color(0x3A2A10));
                    w.fill(new Rectangle2D.Double(x + 0.08, y + 0.08, 0.84, 0.84));
                    w.setColor(YELLOW);
                    w.setStroke(new BasicStroke(0.07f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1f, dash, 0));
                    w.draw(new Rectangle2D.Double(x + 0.12, y + 0.12, 0.76, 0.76));
                }
            }
        w.dispose();
        game.wallsDirty = false;
    }

    private void drawHeatmap(Graphics2D t) {
        double max = 1;
        for (double v : game.visits) max = Math.max(max, v);
        for (int y = 0; y < Maze.H; y++)
            for (int x = 0; x < Maze.W; x++) {
                double v = game.visits[y * Maze.W + x];
                if (v <= 0) continue;
                int a = (int) (255 * (0.08 + 0.5 * v / max));
                t.setColor(new Color(255, 60, 90, Math.min(255, a)));
                t.fill(new Rectangle2D.Double(x, y, 1, 1));
            }
        t.setColor(YELLOW);
        t.setStroke(new BasicStroke(0.08f));
        for (int[] p : game.patrol) {
            t.draw(new Line2D.Double(p[0] + 0.25, p[1] + 0.25, p[0] + 0.75, p[1] + 0.75));
            t.draw(new Line2D.Double(p[0] + 0.75, p[1] + 0.25, p[0] + 0.25, p[1] + 0.75));
        }
    }

    private void drawItems(Graphics2D t) {
        boolean blink = ((int) (game.clock * 4)) % 2 == 0;
        Maze m = game.maze;
        for (int y = 0; y < Maze.H; y++)
            for (int x = 0; x < Maze.W; x++) {
                char c = m.get(x, y);
                if (c == '.') {
                    t.setColor(new Color(0xFFD9B3));
                    t.fill(new Rectangle2D.Double(x + 0.42, y + 0.42, 0.16, 0.16));
                } else if (c == 'o' && (blink || game.state != Game.State.PLAY)) {
                    t.setColor(new Color(0xFFE7C9));
                    t.fill(new Ellipse2D.Double(x + 0.2, y + 0.2, 0.6, 0.6));
                } else if (c == 'b') {
                    Path2D d = new Path2D.Double();
                    d.moveTo(x + 0.5, y + 0.18);
                    d.lineTo(x + 0.78, y + 0.5);
                    d.lineTo(x + 0.5, y + 0.82);
                    d.lineTo(x + 0.22, y + 0.5);
                    d.closePath();
                    t.setColor(CYAN);
                    t.fill(d);
                }
            }

        if (game.fruitTime > 0) {
            double fx = Game.FRUIT_X + 0.5, fy = Game.FRUIT_Y + 0.5;
            t.setColor(GREEN);
            t.setStroke(new BasicStroke(0.07f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            t.draw(new QuadCurve2D.Double(fx - 0.15, fy + 0.05, fx, fy - 0.45, fx + 0.2, fy - 0.38));
            t.draw(new Line2D.Double(fx + 0.15, fy + 0.1, fx + 0.2, fy - 0.38));
            t.setColor(new Color(0xFF2D55));
            t.fill(new Ellipse2D.Double(fx - 0.37, fy - 0.05, 0.4, 0.4));
            t.fill(new Ellipse2D.Double(fx - 0.05, fy, 0.4, 0.4));
        }

        if (game.keyActive && (game.keyTime > 3 || blink)) { // altın anahtar
            double kx = game.keyX + 0.5, ky = game.keyY + 0.5;
            t.setColor(YELLOW);
            t.setStroke(new BasicStroke(0.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            t.draw(new Ellipse2D.Double(kx - 0.34, ky - 0.16, 0.32, 0.32));
            t.draw(new Line2D.Double(kx - 0.02, ky, kx + 0.38, ky));
            t.draw(new Line2D.Double(kx + 0.24, ky, kx + 0.24, ky + 0.16));
            t.draw(new Line2D.Double(kx + 0.36, ky, kx + 0.36, ky + 0.14));
        }
    }

    private void drawGhost(Graphics2D t, Ghost gh) {
        double bob = gh.state == Ghost.State.HOUSE ? Math.sin(game.clock * 6 + gh.x) * 0.12 : 0;
        double cx = gh.x + 0.5, cy = gh.y + 0.5 + bob, r = 0.46;

        if (gh.learner && gh.state == Ghost.State.ACTIVE) {
            t.setColor(new Color(255, 212, 0, 150));
            t.setStroke(new BasicStroke(0.05f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1f, new float[]{0.12f, 0.1f}, 0));
            t.draw(new Ellipse2D.Double(cx - 0.64, cy - 0.64, 1.28, 1.28));
        }

        if (gh.state != Ghost.State.EATEN) {
            boolean flash = gh.frightened && game.frightenedTime < 2 && ((int) (game.frightenedTime * 6)) % 2 == 0;
            Color body = gh.frightened ? (flash ? new Color(0xF4F4FF) : new Color(0x2338FF)) : gh.color;
            Path2D p = new Path2D.Double();
            p.append(new Arc2D.Double(cx - r, cy - 0.04 - r, 2 * r, 2 * r, 0, 180, Arc2D.OPEN), false);
            p.lineTo(cx - r, cy + r);
            int phase = ((int) (game.clock * 8)) % 2;
            double step = 2 * r / 4;
            for (int i = 0; i < 4; i++) {
                double x1 = cx - r + (i + 0.5) * step, x2 = cx - r + (i + 1) * step;
                p.lineTo(x1, cy + r - (i % 2 == phase ? 0.16 : 0));
                p.lineTo(x2, cy + r);
            }
            p.closePath();
            t.setColor(body);
            t.fill(p);

            if (gh.frightened) {
                Color face = flash ? new Color(0xE0263A) : new Color(0xFFD2E0);
                t.setColor(face);
                t.fill(new Rectangle2D.Double(cx - 0.17, cy - 0.12, 0.1, 0.1));
                t.fill(new Rectangle2D.Double(cx + 0.07, cy - 0.12, 0.1, 0.1));
                Path2D mouth = new Path2D.Double();
                for (int i = 0; i <= 4; i++) {
                    double mx = cx - 0.24 + i * 0.12, my = cy + 0.16 + (i % 2 == 1 ? -0.06 : 0);
                    if (i == 0) mouth.moveTo(mx, my); else mouth.lineTo(mx, my);
                }
                t.setStroke(new BasicStroke(0.05f));
                t.draw(mouth);
                return;
            }
        }
        double ex = gh.dx * 0.07, ey = gh.dy * 0.07;
        for (int s = -1; s <= 1; s += 2) {
            t.setColor(Color.WHITE);
            t.fill(new Ellipse2D.Double(cx + s * 0.16 + ex * 0.5 - 0.12, cy - 0.1 + ey * 0.5 - 0.15, 0.24, 0.3));
            t.setColor(new Color(0x1D2BB8));
            t.fill(new Ellipse2D.Double(cx + s * 0.16 + ex * 1.4 - 0.065, cy - 0.1 + ey * 1.4 - 0.065, 0.13, 0.13));
        }
    }

    private void drawPac(Graphics2D t, double x, double y, int fx, int fy, double open, Color c, float alpha) {
        double angle = fx == 1 ? 0 : fx == -1 ? 180 : fy == -1 ? 90 : 270;
        double mouth = Math.min(180, open * 180);
        Graphics2D a = (Graphics2D) t.create();
        a.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, alpha))));
        a.setColor(c);
        if (mouth < 180) a.fill(new Arc2D.Double(x, y, 1, 1, angle + mouth, 360 - 2 * mouth, Arc2D.PIE));
        a.dispose();
    }

    private void drawPlayer(Graphics2D t) {
        PacMan p = game.pac;
        Game.Power pw = game.power;
        if (pw != null) {
            t.setColor(pw.type.color);
            t.setStroke(new BasicStroke(0.07f));
            t.draw(new Ellipse2D.Double(p.x + 0.5 - 0.66, p.y + 0.5 - 0.66, 1.32, 1.32));
            if (pw.type == PowerType.BLINKY && (p.dx != 0 || p.dy != 0)) {
                t.setColor(new Color(255, 59, 59, 150));
                t.setStroke(new BasicStroke(0.06f));
                for (double o : new double[]{-0.25, 0, 0.25}) {
                    double bx = p.x + 0.5 - p.dx * 0.65, by = p.y + 0.5 - p.dy * 0.65;
                    t.draw(new Line2D.Double(bx + o * p.dy, by + o * p.dx, bx - p.dx * 0.4 + o * p.dy, by - p.dy * 0.4 + o * p.dx));
                }
            }
        }
        double open;
        if (game.state == Game.State.DYING) open = Math.min(1, (1.8 - game.anim) / 1.4);
        else if (p.dx != 0 || p.dy != 0) open = 0.04 + 0.2 * Math.abs(Math.sin(game.clock * 14));
        else open = 0.12;
        Color c = game.hunger <= 0 ? new Color(0xC9A800) : YELLOW;
        float alpha = pw != null && pw.type == PowerType.INKY && pw.wallChargeLeft ? 0.75f : 1f;
        drawPac(t, p.x, p.y, p.faceX, p.faceY, open, c, alpha);
    }

    private void drawFloaters(Graphics2D g) {
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, Math.max(12, tile / 2)));
        FontMetrics fm = g.getFontMetrics();
        for (Game.Floater f : game.floaters) {
            float a = (float) Math.min(1, f.life * 2);
            g.setColor(new Color(f.color.getRed(), f.color.getGreen(), f.color.getBlue(), (int) (255 * a)));
            int px = (int) ((f.x + 0.5) * tile) - fm.stringWidth(f.text) / 2;
            int py = (int) ((f.y + 0.4 - (1.2 - f.life) * 0.8) * tile);
            g.drawString(f.text, px, py);
        }
    }

    private void drawOverlay(Graphics2D g, int boardPx) {
        if (game.messageTime > 0) {
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
            FontMetrics fm = g.getFontMetrics();
            int w = fm.stringWidth(game.message) + 28;
            int x = (boardPx - w) / 2;
            g.setColor(new Color(10, 8, 30, 220));
            g.fillRoundRect(x, 10, w, 32, 10, 10);
            g.setColor(LINE);
            g.drawRoundRect(x, 10, w, 32, 10, 10);
            g.setColor(YELLOW);
            g.drawString(game.message, x + 14, 31);
        }

        String title, line1, line2;
        switch (game.state) {
            case TITLE -> { title = "GHOST HUNTER"; line1 = "Eat the blue ghost, steal its power, and use it with Space."; line2 = "If you want to start press ENTER"; }
            case READY -> { title = "READY!"; line1 = "Chapter " + game.level + (game.learnerCount() > 0 ? "  ·  " + game.learnerCount() + " the learning ghost" : ""); line2 = null; }
            case PAUSE -> { title = "PAUSED"; line1 = "DPress ENTER or P to continue"; line2 = null; }
            case OVER -> { title = "THE GAME IS OVER!"; line1 = "Score: " + game.score + "   Highest: " + game.hiScore; line2 = "Want to try again press ENTER"; }
            default -> { return; }
        }
        g.setColor(new Color(5, 4, 12, 185));
        g.fillRect(0, 0, boardPx, boardPx);
        int cy = boardPx / 2 - 30;
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, Math.max(20, tile)));
        centered(g, title, boardPx, cy, YELLOW);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
        centered(g, line1, boardPx, cy + 40, INK);
        if (line2 != null) {
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
            centered(g, line2, boardPx, cy + 76, CYAN);
        }
    }

    private void centered(Graphics2D g, String s, int width, int y, Color c) {
        g.setColor(c);
        g.drawString(s, (width - g.getFontMetrics().stringWidth(s)) / 2, y);
    }



    private void drawSidePanel(Graphics2D g, int boardPx) {
        int x = boardPx + 16, w = SIDE - 32, y = 14;

        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 30));
        g.setColor(YELLOW);
        g.drawString("PAC-MAN", x, y + 28);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        g.setColor(MUTED);
        g.drawString("GHOST HUNTER", x, y + 48);
        y += 62;


        card(g, x, y, w, 104);
        label(g, "Score", x + 12, y + 20);
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 24));
        g.setColor(YELLOW);
        g.drawString(String.valueOf(game.score), x + 12, y + 46);
        label(g, "Highest: " + game.hiScore + "    Chapter: " + game.level, x + 12, y + 70);
        for (int i = 0; i < game.lives; i++) {
            g.setColor(YELLOW);
            g.fill(new Arc2D.Double(x + 12 + i * 22, y + 78, 18, 18, 30, 300, Arc2D.PIE));
        }
        y += 116;


        card(g, x, y, w, 92);
        label(g, "Stolen power", x + 12, y + 20);
        Game.Power pw = game.power;
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        if (pw != null) {
            g.setColor(pw.type.color);
            g.fillOval(x + 12, y + 30, 12, 12);
            g.setColor(INK);
            g.drawString(pw.type.label, x + 30, y + 42);
            g.drawString((int) Math.ceil(pw.time) + " sn", x + w - 52, y + 42);
            bar(g, x + 12, y + 52, w - 24, pw.time / 10, pw.type.color);
            String desc = pw.type == PowerType.INKY && !pw.wallChargeLeft ? "A wall penetration was used." : pw.type.description;
            small(g, desc, x + 12, y + 82, w - 24);
        } else {
            g.setColor(INK);
            g.drawString("No Power", x + 12, y + 42);
            bar(g, x + 12, y + 52, w - 24, 0, MUTED);
            small(g, "Eat blue ghost.", x + 12, y + 82, w - 24);
        }
        y += 104;


        card(g, x, y, w, 100);
        label(g, "Starving", x + 12, y + 20);
        String hText = game.hunger <= 0 ? "Hungry! 30% slower" : game.hunger < 35 ? "You're starving!" : "Full";
        g.setColor(INK);
        g.drawString(hText, x + w - 12 - g.getFontMetrics().stringWidth(hText), y + 20);
        Color hc = game.hunger <= 0 ? RED : game.hunger < 35 ? ORANGE : GREEN;
        bar(g, x + 12, y + 30, w - 24, game.hunger / 100, hc);
        label(g, "Combo", x + 12, y + 66);
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 20));
        g.setColor(CYAN);
        String mul = "x" + game.multiplier();
        g.drawString(mul, x + w - 12 - g.getFontMetrics().stringWidth(mul), y + 68);
        small(g, game.combo + " feed one after another", x + 12, y + 88, w - 24);
        y += 112;


        card(g, x, y, w, 76);
        label(g, "Learning Ghosts", x + 12, y + 20);
        StringBuilder names = new StringBuilder();
        for (Ghost gh : game.ghosts) if (gh.learner) names.append(names.length() > 0 ? " and " : "").append(gh.name);
        String lt = names.length() > 0 ? names + " patrolling your favorite corridors."
                : game.level > 1 ? "There aren't enough clues yet." : "In level 2, a ghost learns your route.";
        small(g, lt, x + 12, y + 42, w - 24);
        y += 88;

        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        g.setColor(MUTED);
        String[] keys = {"Arrow keys / WASD: move", "Space: use power", "P / Esc: pause", "H: heat map " + (game.showHeat ? "(on)" : "(off)")};
        for (String k : keys) {
            if (y + 16 > getHeight()) break;
            g.drawString(k, x + 4, y + 14);
            y += 20;
        }
    }

    private void card(Graphics2D g, int x, int y, int w, int h) {
        g.setColor(CARD);
        g.fillRoundRect(x, y, w, h, 16, 16);
        g.setColor(LINE);
        g.drawRoundRect(x, y, w, h, 16, 16);
    }

    private void label(Graphics2D g, String s, int x, int y) {
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        g.setColor(MUTED);
        g.drawString(s, x, y);
    }

    private void bar(Graphics2D g, int x, int y, int w, double ratio, Color c) {
        g.setColor(new Color(0x0B0820));
        g.fillRoundRect(x, y, w, 10, 10, 10);
        g.setColor(c);
        g.fillRoundRect(x, y, (int) (w * Math.max(0, Math.min(1, ratio))), 10, 10, 10);
    }


    private void small(Graphics2D g, String s, int x, int y, int width) {
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        g.setColor(MUTED);
        FontMetrics fm = g.getFontMetrics();
        StringBuilder line = new StringBuilder();
        for (String word : s.split(" ")) {
            String test = line.length() == 0 ? word : line + " " + word;
            if (fm.stringWidth(test) > width && line.length() > 0) {
                g.drawString(line.toString(), x, y);
                y += 16;
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(test);
            }
        }
        g.drawString(line.toString(), x, y);
    }
}
