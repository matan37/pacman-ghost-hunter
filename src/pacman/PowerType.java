package pacman;

import java.awt.Color;


public enum PowerType {
    BLINKY("Speed", new Color(0xFF3B3B), "You're 50% faster."),
    PINKY("Teleport", new Color(0xFF7AB8), "Space: Move 3 squares in the direction you're facing."),
    INKY("Ghost Mode", new Color(0x3FE0FF), "Space: Go through the wall in front of you once."),
    CLYDE("Trap", new Color(0xFFA23B), "You left a fake Pac; the ghosts are chasing it.");

    public final String label;
    public final Color color;
    public final String description;

    PowerType(String label, Color color, String description) {
        this.label = label;
        this.color = color;
        this.description = description;
    }
}
