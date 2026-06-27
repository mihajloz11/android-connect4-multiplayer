package rs.student.connect4.server;

import java.util.Objects;

public class GameSession {
    final int id;
    final String a; // inviter
    final String b;
    String turn;

    boolean rematchA=false, rematchB=false;

    public GameSession(int id, String inviter, String other) {
        this.id = id; this.a = inviter; this.b = other;
        this.turn = inviter; // inicijator igra prvi
    }

    ClientHandler h(String user){ return ServerMain.clients.get(user); }
    ClientHandler opp(String user){ return h(Objects.equals(user,a)? b : a); }

    synchronized void onMove(String from, int col) {
        if (!Objects.equals(from, turn)) { h(from).send("ERROR|Wait for opponent turn"); return; }
        ClientHandler other = opp(from);
        if (other != null) {
            other.send("OPPONENT_MOVE|" + id + "|" + col);
            other.send("YOUR_TURN|" + id);
            turn = other.username;
        }
    }

    synchronized void onRematchOffer(String from) {
        if (from.equals(a)) rematchA = true; else rematchB = true;
        opp(from).send("REMATCH_REQUEST|" + from + "|" + id);
        checkRematch();
    }
    synchronized void onRematchResponse(String from, boolean accept) {
        if (!accept) {
            endAndFreePlayers();
            h(from).send("REMATCH_RESULT|" + id + "|END");
            opp(from).send("REMATCH_RESULT|" + id + "|END");
            return;
        }
        if (from.equals(a)) rematchA = true; else rematchB = true;
        checkRematch();
    }

    private void checkRematch() {
        if (rematchA && rematchB) {
            rematchA = false;
            rematchB = false;
            turn = b; // swap starter for the next round while keeping the same game id
            h(a).send("REMATCH_RESULT|" + id + "|START_NEW|OPPONENT_START");
            h(b).send("REMATCH_RESULT|" + id + "|START_NEW|YOU_START");
            h(b).send("YOUR_TURN|" + id);
        }
    }

    synchronized void onDisconnect(String who) {
        ClientHandler other = opp(who);
        if (other != null) {
            other.send("PLAYER_LEFT|" + id + "|" + who);
            ServerMain.available.add(other.username);
            ServerMain.broadcastAvailable();
        }
        ServerMain.games.remove(id);
    }

    private void endAndFreePlayers() {
        ServerMain.available.add(a);
        ServerMain.available.add(b);
        ServerMain.games.remove(id);
        ServerMain.broadcastAvailable();
    }
}
