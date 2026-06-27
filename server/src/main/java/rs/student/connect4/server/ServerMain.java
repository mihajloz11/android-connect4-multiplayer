package rs.student.connect4.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class ServerMain {

    public static final int DEFAULT_PORT = 5555;

    static final Map<String, ClientHandler> clients = new ConcurrentHashMap<>();
    static final Set<String> available = Collections.synchronizedSet(new HashSet<>());
    static final Map<Integer, GameSession> games = new ConcurrentHashMap<>();
    static final AtomicInteger gameIdSeq = new AtomicInteger(1);

    public static void main(String[] args) throws IOException {
        int port = DEFAULT_PORT;
        if (args.length == 1) port = Integer.parseInt(args[0]);

        try (ServerSocket ss = new ServerSocket(port)) {
            System.out.println("Connect4 server listening on port " + port);
            while (true) {
                Socket s = ss.accept();
                ClientHandler h = new ClientHandler(s);
                h.start();
            }
        }
    }

    static void broadcastAvailable() {
        String payload;
        synchronized (available) { payload = "AVAILABLE|" + String.join(",", available); }
        for (ClientHandler ch : clients.values()) {
            if (ch != null && ch.username != null && available.contains(ch.username)) {
                ch.send(payload);
            }
        }
        System.out.println("[AVAILABLE] -> " + payload);
    }

    static void register(String username, ClientHandler ch) {
        clients.put(username, ch);
        available.add(username);
        ch.send("REGISTERED|OK");
        broadcastAvailable();
    }

    static void removeClient(String username) {
        if (username == null) return;
        available.remove(username);
        clients.remove(username);
        games.values().forEach(g -> g.onDisconnect(username));
        broadcastAvailable();
    }

    static void invite(String from, String to) {
        if (from == null || to == null) return;
        from = from.trim(); to = to.trim();
        System.out.println("[INVITE] from=" + from + " to=" + to);

        ClientHandler opp = clients.get(to);
        if (opp == null) { ClientHandler caller = clients.get(from); if (caller != null) caller.send("ERROR|Opponent not available"); return; }
        if (!available.contains(to)) { ClientHandler caller = clients.get(from); if (caller != null) caller.send("ERROR|Opponent busy"); return; }

        opp.send("INVITE|" + from);
        System.out.println("[INVITE] sent to " + to + " from " + from);
    }

    static void inviteResponse(String from, String to, boolean accept) {
        ClientHandler inviter = clients.get(to);
        ClientHandler responder = clients.get(from);
        if (inviter == null || responder == null) return;

        if (!accept) { inviter.send("INVITE_DECLINED|" + from); broadcastAvailable(); return; }

        int gid = gameIdSeq.getAndIncrement();
        GameSession g = new GameSession(gid, inviter.username, responder.username);
        games.put(gid, g);

        available.remove(inviter.username);
        available.remove(responder.username);
        broadcastAvailable();

        inviter.send("GAME_START|" + gid + "|YOU_START|" + responder.username);
        responder.send("GAME_START|" + gid + "|OPPONENT_START|" + inviter.username);
        inviter.send("YOUR_TURN|" + gid);
    }

    static void move(String from, int gid, int col) {
        GameSession g = games.get(gid);
        if (g == null) { ClientHandler c = clients.get(from); if (c != null) c.send("ERROR|No such game"); return; }
        g.onMove(from, col);
    }

    static void rematchOffer(String from, int gid) { GameSession g = games.get(gid); if (g != null) g.onRematchOffer(from); }
    static void rematchResponse(String from, int gid, boolean accept) { GameSession g = games.get(gid); if (g != null) g.onRematchResponse(from, accept); }
}
