package rs.student.connect4.ui.main;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.util.TypedValue;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import rs.student.connect4.R;
import rs.student.connect4.data.model.Board;
import rs.student.connect4.net.NetworkService;

public class MainActivity extends AppCompatActivity implements NetworkService.Listener {

    private GridLayout gridBoard;
    private TextView txtStatus;
    private ImageView[][] cells;

    private Board board;
    private int gameId;
    private boolean myTurn;
    private String opponent;
    private String myUsername;

    private boolean gameOver = false;     // kontrola posle kraja
    private boolean iOfferedRematch = false;

    private NetworkService service;
    private boolean bound = false;

    private final ServiceConnection conn = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            NetworkService.LocalBinder b = (NetworkService.LocalBinder) binder;
            service = b.getService();
            service.setListener(MainActivity.this);
            bound = true;
            updateStatus();
        }
        @Override public void onServiceDisconnected(ComponentName name) { bound = false; service = null; }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Intent i = getIntent();
        gameId     = i.getIntExtra("gameId", -1);
        myTurn     = i.getBooleanExtra("youStart", false);
        opponent   = i.getStringExtra("opponent");
        myUsername = i.getStringExtra("username");

        board = new Board();

        gridBoard = findViewById(R.id.gridBoard);
        txtStatus = findViewById(R.id.txtStatus);

        gridBoard.setRowCount(Board.ROWS);
        gridBoard.setColumnCount(Board.COLS);

        cells = new ImageView[Board.ROWS][Board.COLS];
        drawBoard();
        updateStatus();
    }

    @Override protected void onStart() {
        super.onStart();
        bindService(new Intent(this, NetworkService.class), conn, Context.BIND_AUTO_CREATE);
    }
    @Override protected void onStop() {
        super.onStop();
        if (bound) { unbindService(conn); bound = false; }
    }

    private void updateStatus() {
        if (gameOver) {
            txtStatus.setText("Igra završena");
        } else {
            txtStatus.setText(myTurn ? "Na potezu: " + myUsername : "Čeka se " + opponent);
        }
    }

    private void drawBoard() {
        gridBoard.removeAllViews();
        int size = dp(56);
        for (int r = 0; r < Board.ROWS; r++) {
            for (int c = 0; c < Board.COLS; c++) {
                final int col = c;
                ImageView cell = new ImageView(this);
                cell.setImageResource(R.drawable.disc_empty);

                GridLayout.LayoutParams p = new GridLayout.LayoutParams(
                        GridLayout.spec(r), GridLayout.spec(c));
                p.width = size; p.height = size;
                p.setMargins(dp(4), dp(4), dp(4), dp(4));
                cell.setLayoutParams(p);

                cell.setOnClickListener(v -> handleTap(col));
                cells[r][c] = cell;
                gridBoard.addView(cell);
            }
        }
    }

    private void handleTap(int col) {
        if (gameOver) { Toast.makeText(this, "Partija je gotova.", Toast.LENGTH_SHORT).show(); return; }
        if (!myTurn)   { Toast.makeText(this, "Nisi na potezu.",   Toast.LENGTH_SHORT).show(); return; }
        if (!board.dropDisc(col)) { Toast.makeText(this, "Kolona je puna.", Toast.LENGTH_SHORT).show(); return; }

        updateUI();

        if (board.checkWin()) {
            gameOver = true;
            updateStatus();
            // pošalji potez protivniku (poslednji)
            if (bound) service.sendMove(gameId, col);
            showEndDialog(true); // ja sam pobedio
            return;
        }

        // normalan tok: pošalji potez, predaj potez protivniku
        if (bound) service.sendMove(gameId, col);
        board.switchPlayer();
        myTurn = false;
        updateStatus();
    }

    private void updateUI() {
        int[][] g = board.getGrid();
        for (int r = 0; r < Board.ROWS; r++) {
            for (int c = 0; c < Board.COLS; c++) {
                int v = g[r][c];
                cells[r][c].setImageResource(
                        v == 1 ? R.drawable.disc_red :
                                v == 2 ? R.drawable.disc_blue :
                                        R.drawable.disc_empty
                );
            }
        }
    }

    private int dp(int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }

    // ------ kraj partije + revanš dijalozi ------

    private void showEndDialog(boolean iWon) {
        String msg = iWon ? "Pobedio si! Revanš?" : "Protivnik je pobedio. Revanš?";
        new AlertDialog.Builder(this)
                .setTitle("Kraj partije")
                .setMessage(msg)
                .setPositiveButton("Da", (d, w) -> {
                    iOfferedRematch = true;
                    if (bound) service.offerRematch(gameId);     // pošalji zahtev za revanš
                    Toast.makeText(this, "Zatražen revanš…", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Ne", (d, w) -> {
                    if (bound) service.respondRematch(gameId, false); // odbijam odmah
                    finish(); // nazad na ekran sa listom
                })
                .setCancelable(false)
                .show();
    }

    private void startNewGame(boolean youStart) {
        board.reset();
        updateUI();
        gameOver = false;
        myTurn = youStart;            // server određuje ko sada počinje (zamena uloga)
        iOfferedRematch = false;
        updateStatus();
        Toast.makeText(this, youStart ? "Ti počinješ!" : (opponent + " počinje!"), Toast.LENGTH_SHORT).show();
    }

    // ---- NetworkService.Listener ----
    @Override public void onRegistered() {}
    @Override public void onAvailable(String[] users) {}
    @Override public void onInvite(String fromUser) {}
    @Override public void onInviteDeclined(String byUser) {}
    @Override public void onGameStart(int gid, boolean youStart, String opp) {}

    @Override public void onYourTurn(int gid) {
        if (gid != gameId || gameOver) return;
        runOnUiThread(() -> { myTurn = true; updateStatus(); });
    }

    @Override public void onOpponentMove(int gid, int col) {
        if (gid != gameId) return;
        runOnUiThread(() -> {
            if (board.dropDisc(col)) {
                updateUI();
                if (board.checkWin()) {
                    gameOver = true;
                    updateStatus();
                    showEndDialog(false); // protivnik je pobedio
                } else {
                    board.switchPlayer();
                    myTurn = true;
                    updateStatus();
                }
            }
        });
    }

    @Override public void onError(String message) {
        runOnUiThread(() -> Toast.makeText(this, "Greška: " + message, Toast.LENGTH_SHORT).show());
    }

    // Kada protivnik traži revanš
    @Override public void onRematchRequest(String fromUser, int gid) {
        if (gid != gameId) return;
        runOnUiThread(() -> new AlertDialog.Builder(this)
                .setTitle("Revanš?")
                .setMessage(fromUser + " želi novu partiju. Prihvataš?")
                .setPositiveButton("Prihvati", (d, w) -> {
                    if (bound) service.respondRematch(gameId, true);
                    // Sačekaj odgovor servera (onRematchResultStartNew)
                })
                .setNegativeButton("Odbij", (d, w) -> {
                    if (bound) service.respondRematch(gameId, false);
                    finish();
                })
                .setCancelable(false)
                .show());
    }

    // Server je odlučio da počinje nova partija
    @Override public void onRematchResultStartNew(int gid, boolean youStart) {
        if (gid != gameId) return;
        runOnUiThread(() -> startNewGame(youStart));
    }

    // Protivnik (ili ja) odbio – vraćamo se
    @Override public void onRematchEnded(int gid) {
        if (gid != gameId) return;
        runOnUiThread(this::finish);
    }

    @Override public void onPlayerLeft(int gid, String who) {
        if (gid != gameId) return;
        runOnUiThread(() -> {
            Toast.makeText(this, who + " je napustio igru.", Toast.LENGTH_LONG).show();
            finish();
        });
    }
}
