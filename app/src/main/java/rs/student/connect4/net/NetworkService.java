package rs.student.connect4.net;

import android.app.Service;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;
import android.util.Log;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class NetworkService extends Service {

    public interface Listener {
        void onRegistered();
        void onAvailable(String[] users);
        void onInvite(String fromUser);
        void onInviteDeclined(String byUser);
        void onGameStart(int gameId, boolean youStart, String opponent);
        void onYourTurn(int gameId);
        void onOpponentMove(int gameId, int col);
        void onError(String message);
        void onRematchRequest(String fromUser, int gameId);
        void onRematchResultStartNew(int gameId, boolean youStart);
        void onRematchEnded(int gameId);
        void onPlayerLeft(int gameId, String who);
    }

    private static final String TAG = "NetSvc";

    public class LocalBinder extends Binder { public NetworkService getService(){ return NetworkService.this; } }
    private final IBinder binder = new LocalBinder();

    private Listener listener;

    // Jedna nit za I/O (connect + read petlja), jedna za slanje
    private final ExecutorService ioExec    = Executors.newSingleThreadExecutor();
    private final ExecutorService writeExec = Executors.newSingleThreadExecutor();

    private Socket socket;
    private BufferedReader in;
    private BufferedWriter out;

    @Override public IBinder onBind(Intent intent) { return binder; }
    public void setListener(Listener l){ this.listener = l; }

    // ------------------ CONNECT (U POZADINI) ------------------
    public void connect(String host, int port, String username) {
        ioExec.execute(() -> {
            closeQuiet();
            try {
                Log.d(TAG, "Connecting to " + host + ":" + port);
                socket = new Socket(host, port);               // <— pozadinska nit
                socket.setTcpNoDelay(true);
                socket.setKeepAlive(true);

                in  = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

                sendAsync("REGISTER|" + username.trim());

                // READ petlja (u istoj pozadinskoj niti)
                String line;
                while ((line = in.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty()) continue;
                    Log.d(TAG, "<-- " + line);
                    handle(line);
                }
            } catch (IOException e) {
                Log.e(TAG, "connect/read error", e);
                if (listener != null) listener.onError("Veza prekinuta ili neuspešno povezivanje.");
            } finally {
                closeQuiet();
            }
        });
    }

    public void disconnect() {
        sendAsync("DISCONNECT");
        closeQuiet();
    }

    // ------------------ JAVNE KOMANDE ------------------
    public void requestInvite(String opponent) { sendAsync("INVITE|" + opponent); }
    public void respondInvite(String opponent, boolean accept) { sendAsync("INVITE_RESPONSE|" + opponent + "|" + (accept ? "ACCEPT" : "REJECT")); }
    public void sendMove(int gameId, int col) { sendAsync("MOVE|" + gameId + "|" + col); }
    public void offerRematch(int gameId) { sendAsync("REMATCH_OFFER|" + gameId); }
    public void respondRematch(int gameId, boolean accept) { sendAsync("REMATCH_RESPONSE|" + gameId + "|" + (accept ? "ACCEPT" : "REJECT")); }

    // ------------------ SLANJE (U POZADINI) ------------------
    private void sendAsync(String s) {
        writeExec.execute(() -> {
            try {
                if (out == null || socket == null || socket.isClosed()) {
                    if (listener != null) listener.onError("Veza nije spremna. Pokušaj ponovo.");
                    return;
                }
                Log.d(TAG, "--> " + s);
                synchronized (out) {
                    out.write(s);
                    out.write("\r\n");   // CRLF zbog readLine() na serveru
                    out.flush();
                }
            } catch (Exception e) {
                Log.e(TAG, "send error", e);
                if (listener != null) listener.onError("Slanje nije uspelo.");
            }
        });
    }

    // ------------------ PRIJEM ------------------
    private void handle(String line) {
        if (listener == null) return;
        String[] p = line.split("\\|");
        String cmd = p[0];

        switch (cmd) {
            case "REGISTERED":
                listener.onRegistered(); break;

            case "AVAILABLE":
                String[] users = (p.length>=2 && p[1].length()>0) ? p[1].split(",") : new String[0];
                listener.onAvailable(users); break;

            case "INVITE":
                if (p.length>=2) listener.onInvite(p[1]); break;

            case "INVITE_DECLINED":
                if (p.length>=2) listener.onInviteDeclined(p[1]); break;

            case "GAME_START":
                if (p.length>=4) {
                    int gid = safeInt(p[1]);
                    boolean youStart = "YOU_START".equalsIgnoreCase(p[2]);
                    listener.onGameStart(gid, youStart, p[3]);
                }
                break;

            case "YOUR_TURN":
                if (p.length>=2) listener.onYourTurn(safeInt(p[1])); break;

            case "OPPONENT_MOVE":
                if (p.length>=3) listener.onOpponentMove(safeInt(p[1]), safeInt(p[2])); break;

            case "ERROR":
                listener.onError(p.length>=2 ? p[1] : "ERROR"); break;

            case "REMATCH_REQUEST":
                if (p.length>=3) listener.onRematchRequest(p[1], safeInt(p[2])); break;

            case "REMATCH_RESULT":
                if (p.length >= 3) {
                    int gid = safeInt(p[1]);
                    if ("START_NEW".equalsIgnoreCase(p[2])) {
                        boolean youStart = p.length >= 4 && "YOU_START".equalsIgnoreCase(p[3]);
                        listener.onRematchResultStartNew(gid, youStart);
                    } else if ("END".equalsIgnoreCase(p[2])) {
                        listener.onRematchEnded(gid);
                    }
                }
                break;

            case "PLAYER_LEFT":
                if (p.length>=3) listener.onPlayerLeft(safeInt(p[1]), p[2]); break;
        }
    }

    private int safeInt(String s) { try { return Integer.parseInt(s); } catch (Exception e) { return -1; } }

    private synchronized void closeQuiet() {
        try { if (in != null) in.close(); } catch (Exception ignored) {}
        try { if (out != null) out.close(); } catch (Exception ignored) {}
        try { if (socket != null) socket.close(); } catch (Exception ignored) {}
        in = null; out = null; socket = null;
    }
}
