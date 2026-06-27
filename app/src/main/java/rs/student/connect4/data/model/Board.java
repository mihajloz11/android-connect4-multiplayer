package rs.student.connect4.data.model;

public class Board {
    public static final int ROWS = 6;
    public static final int COLS = 7;

    private final int[][] grid;   // 0 = prazno, 1 = igrač 1, 2 = igrač 2
    private int currentPlayer;

    public Board() {
        grid = new int[ROWS][COLS];
        reset();
    }

    public void reset() {
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                grid[r][c] = 0;
            }
        }
        currentPlayer = 1; // prvi počinje
    }

    public int getCurrentPlayer() {
        return currentPlayer;
    }

    public boolean isColumnFull(int col) {
        return grid[0][col] != 0;
    }

    // Pokušaj da ubaciš disk u kolonu
    public boolean dropDisc(int col) {
        if (col < 0 || col >= COLS || isColumnFull(col)) return false;

        for (int row = ROWS - 1; row >= 0; row--) {
            if (grid[row][col] == 0) {
                grid[row][col] = currentPlayer;
                return true;
            }
        }
        return false;
    }

    // Provjera pobjede nakon poteza
    public boolean checkWin() {
        // horizontalno
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c <= COLS - 4; c++) {
                if (grid[r][c] != 0 &&
                        grid[r][c] == grid[r][c + 1] &&
                        grid[r][c] == grid[r][c + 2] &&
                        grid[r][c] == grid[r][c + 3]) {
                    return true;
                }
            }
        }

        // vertikalno
        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r <= ROWS - 4; r++) {
                if (grid[r][c] != 0 &&
                        grid[r][c] == grid[r + 1][c] &&
                        grid[r][c] == grid[r + 2][c] &&
                        grid[r][c] == grid[r + 3][c]) {
                    return true;
                }
            }
        }

        // dijagonala ↘
        for (int r = 0; r <= ROWS - 4; r++) {
            for (int c = 0; c <= COLS - 4; c++) {
                if (grid[r][c] != 0 &&
                        grid[r][c] == grid[r + 1][c + 1] &&
                        grid[r][c] == grid[r + 2][c + 2] &&
                        grid[r][c] == grid[r + 3][c + 3]) {
                    return true;
                }
            }
        }

        // dijagonala ↙
        for (int r = 3; r < ROWS; r++) {
            for (int c = 0; c <= COLS - 4; c++) {
                if (grid[r][c] != 0 &&
                        grid[r][c] == grid[r - 1][c + 1] &&
                        grid[r][c] == grid[r - 2][c + 2] &&
                        grid[r][c] == grid[r - 3][c + 3]) {
                    return true;
                }
            }
        }

        return false;
    }

    public void switchPlayer() {
        currentPlayer = (currentPlayer == 1) ? 2 : 1;
    }

    public int[][] getGrid() {
        return grid;
    }
}
