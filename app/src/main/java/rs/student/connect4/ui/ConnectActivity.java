package rs.student.connect4.ui;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;

import rs.student.connect4.R;
import rs.student.connect4.net.NetworkService;
import rs.student.connect4.ui.main.MainActivity;

public class ConnectActivity extends AppCompatActivity implements NetworkService.Listener {

    private EditText etIp, etPort, etUsername;
    private Button btnConnect, btnInvite;
    private ListView lvPlayers;
    private ArrayAdapter<String> adapter;
    private final List<String> available = new ArrayList<>();
    private String myUsername = "";

    private NetworkService service;
    private boolean bound = false;

    private final ServiceConnection conn = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            NetworkService.LocalBinder b = (NetworkService.LocalBinder) binder;
            service = b.getService();
            service.setListener(ConnectActivity.this);
            bound = true;
        }
        @Override public void onServiceDisconnected(ComponentName name) { bound = false; service = null; }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_connect);

        etIp = findViewById(R.id.etIp);
        etPort = findViewById(R.id.etPort);
        etUsername = findViewById(R.id.etUsername);
        btnConnect = findViewById(R.id.btnConnect);
        btnInvite = findViewById(R.id.btnInvite);
        lvPlayers = findViewById(R.id.lvPlayers);

        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_single_choice, available);
        lvPlayers.setAdapter(adapter);
        lvPlayers.setChoiceMode(ListView.CHOICE_MODE_SINGLE);

        btnInvite.setEnabled(false); // enable tek nakon REGISTERED

        btnConnect.setOnClickListener(v -> {
            String host = etIp.getText().toString().trim();
            String portStr = etPort.getText().toString().trim();
            myUsername = etUsername.getText().toString().trim();

            if (host.isEmpty() || portStr.isEmpty() || myUsername.isEmpty()) {
                Toast.makeText(this, "Upiši IP, port i korisničko ime", Toast.LENGTH_SHORT).show();
                return;
            }
            int port;
            try { port = Integer.parseInt(portStr); }
            catch (NumberFormatException e) { Toast.makeText(this,"Neispravan port",Toast.LENGTH_SHORT).show(); return; }

            if (!bound || service == null) {
                Toast.makeText(this, "Servis se inicijalizuje… pokušaj ponovo za sekund", Toast.LENGTH_SHORT).show();
                return;
            }

            btnConnect.setEnabled(false);
            service.connect(host, port, myUsername);
        });

        btnInvite.setOnClickListener(v -> {
            if (!bound || service == null) { Toast.makeText(this, "Niste povezani na servis", Toast.LENGTH_SHORT).show(); return; }
            int pos = lvPlayers.getCheckedItemPosition();
            if (pos == ListView.INVALID_POSITION) { Toast.makeText(this, "Selektuj igrača", Toast.LENGTH_SHORT).show(); return; }
            String opponent = available.get(pos);
            if (opponent.equals(myUsername)) { Toast.makeText(this, "Ne možeš pozvati sebe :)", Toast.LENGTH_SHORT).show(); return; }
            service.requestInvite(opponent.trim());
            Toast.makeText(this, "Pozivam: " + opponent, Toast.LENGTH_SHORT).show();
        });
    }

    @Override protected void onStart() {
        super.onStart();
        // start + bind je stabilnije
        Intent si = new Intent(this, NetworkService.class);
        startService(si);
        bindService(si, conn, Context.BIND_AUTO_CREATE);
    }

    @Override protected void onStop() {
        super.onStop();
        if (bound) { unbindService(conn); bound = false; }
    }

    // ---- Listener ----
    @Override public void onRegistered() {
        runOnUiThread(() -> {
            Toast.makeText(this, "Registrovan", Toast.LENGTH_SHORT).show();
            btnInvite.setEnabled(true);
        });
    }

    @Override public void onAvailable(String[] users) {
        runOnUiThread(() -> {
            available.clear();
            if (users != null) {
                for (String u : users) {
                    if (u != null && !u.isEmpty() && !u.equals(myUsername)) available.add(u);
                }
            }
            if (adapter != null) adapter.notifyDataSetChanged();
        });
    }

    @Override public void onInvite(String fromUser) {
        runOnUiThread(() -> new AlertDialog.Builder(this)
                .setTitle("Poziv na igru")
                .setMessage(fromUser + " te zove. Prihvati?")
                .setPositiveButton("Prihvati", (d,w)-> service.respondInvite(fromUser, true))
                .setNegativeButton("Odbij", (d,w)-> service.respondInvite(fromUser, false))
                .show());
    }

    @Override public void onInviteDeclined(String byUser) {
        runOnUiThread(() -> Toast.makeText(this, byUser + " je odbio.", Toast.LENGTH_SHORT).show());
    }

    @Override public void onGameStart(int gameId, boolean youStart, String opponent) {
        runOnUiThread(() -> {
            Intent i = new Intent(this, MainActivity.class);
            i.putExtra("gameId", gameId);
            i.putExtra("youStart", youStart);
            i.putExtra("opponent", opponent);
            i.putExtra("username", myUsername);
            startActivity(i);
        });
    }

    @Override public void onYourTurn(int gameId) {}
    @Override public void onOpponentMove(int gameId, int col) {}

    @Override public void onError(String message) {
        runOnUiThread(() -> {
            btnConnect.setEnabled(true);
            Toast.makeText(this, "Greška: " + message, Toast.LENGTH_LONG).show();
        });
    }

    @Override public void onRematchRequest(String fromUser, int gameId) {}
    @Override public void onRematchResultStartNew(int gameId, boolean youStart) {}
    @Override public void onRematchEnded(int gameId) {}
    @Override public void onPlayerLeft(int gameId, String who) {}
}
