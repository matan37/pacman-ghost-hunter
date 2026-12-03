package pacman;


public class Maze {
    public static final int W = 21, H = 21;

    private static final String[] MAP = {
        "#####################",
        "#.........#.........#",
        "#o###.###.#.###.###o#",
        "#...................#",
        "#.###.#.#####.#.###.#",
        "#.....#...#...#.....#",
        "#####.###.#.###.#####",
        "XXXX#.#.......#.#XXXX",
        "#####.#.##-##.#.#####",
        "     .#.#GGG#.#.     ",
        "#####.#.#####.#.#####",
        "XXXX#.#.......#.#XXXX",
        "#####.#.#####.#.#####",
        "#.........#.........#",
        "#.###.###.#.###.###.#",
        "#o..#...........#..o#",
        "###.#.#.#####.#.#.###",
        "#.....#...#...#.....#",
        "#.###KKK#.#.#KKK###.#",
        "#...................#",
        "#####################"
    };

    private final char[][] grid = new char[H][W];

    public Maze() {
        reset();
    }

    public void reset() {
        for (int y = 0; y < H; y++) grid[y] = MAP[y].toCharArray();
    }


    public static int wrapX(int x) {
        return ((x % W) + W) % W;
    }

    public char get(int x, int y) {
        if (y < 0 || y >= H) return 'X';
        return grid[y][wrapX(x)];
    }

    public void set(int x, int y, char c) {
        grid[y][wrapX(x)] = c;
    }


    public boolean pacOk(int x, int y) {
        return "#XK-G".indexOf(get(x, y)) < 0;
    }

    public boolean isWall(int x, int y) {
        return x >= 0 && x < W && y >= 0 && y < H && grid[y][x] == '#';
    }

    public int countPellets() {
        int n = 0;
        for (char[] row : grid)
            for (char c : row)
                if (c == '.' || c == 'o') n++;
        return n;
    }


    public void unlockSecret() {
        for (char[] row : grid)
            for (int x = 0; x < W; x++)
                if (row[x] == 'K') row[x] = 'b';
    }
}
