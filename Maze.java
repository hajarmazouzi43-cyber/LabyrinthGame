package labyrinthgame;

import java.util.Random;
import java.util.Stack;

public class Maze {

    private int rows;
    private int cols;
    private int[][] cells;
    private boolean[][] visited;
    private Random random = new Random();

    public static final int HAUT   = 1;
    public static final int DROITE = 2;
    public static final int BAS    = 4;
    public static final int GAUCHE = 8;
    public static final int TOUS   = HAUT | DROITE | BAS | GAUCHE;

    public Maze(int rows, int cols) {
        this.rows = rows;
        this.cols = cols;
        cells   = new int[rows][cols];
        visited = new boolean[rows][cols];
        for (int r = 0; r < rows; r++)
            for (int c = 0; c < cols; c++)
                cells[r][c] = TOUS;
        generateDFS(0, 0);
    }

    private void generateDFS(int startR, int startC) {
        Stack<int[]> stack = new Stack<>();
        stack.push(new int[]{startR, startC});
        visited[startR][startC] = true;
        while (!stack.isEmpty()) {
            int[] current = stack.peek();
            int r = current[0], c = current[1];
            int[] neighbor = getUnvisitedNeighbor(r, c);
            if (neighbor != null) {
                int nr = neighbor[0], nc = neighbor[1];
                removeWall(r, c, nr, nc);
                visited[nr][nc] = true;
                stack.push(new int[]{nr, nc});
            } else {
                stack.pop();
            }
        }
    }

    private int[] getUnvisitedNeighbor(int r, int c) {
        int[][] directions = {{-1,0},{0,1},{1,0},{0,-1}};
        java.util.List<int[]> neighbors = new java.util.ArrayList<>();
        for (int[] d : directions) {
            int nr = r + d[0], nc = c + d[1];
            if (nr >= 0 && nr < rows && nc >= 0 && nc < cols && !visited[nr][nc])
                neighbors.add(new int[]{nr, nc});
        }
        if (neighbors.isEmpty()) return null;
        return neighbors.get(random.nextInt(neighbors.size()));
    }

    private void removeWall(int r, int c, int nr, int nc) {
        if      (nr == r - 1) { cells[r][c] &= ~HAUT;   cells[nr][nc] &= ~BAS;    }
        else if (nc == c + 1) { cells[r][c] &= ~DROITE; cells[nr][nc] &= ~GAUCHE; }
        else if (nr == r + 1) { cells[r][c] &= ~BAS;    cells[nr][nc] &= ~HAUT;   }
        else if (nc == c - 1) { cells[r][c] &= ~GAUCHE; cells[nr][nc] &= ~DROITE; }
    }

    public boolean hasWall(int r, int c, int direction) {
        return (cells[r][c] & direction) != 0;
    }

    public int getRows() { return rows; }
    public int getCols() { return cols; }
}
