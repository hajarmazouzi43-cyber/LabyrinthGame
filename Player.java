package labyrinthgame;

public class Player {

    private int row;
    private int col;

    public Player(int row, int col) {
        this.row = row;
        this.col = col;
    }

    public void move(int dr, int dc) {
        row += dr;
        col += dc;
    }

    public int getRow() { return row; }
    public int getCol() { return col; }
}
