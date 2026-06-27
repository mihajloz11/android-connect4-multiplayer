package rs.student.connect4.server;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class ClientHandler extends Thread {
    final Socket socket;
    BufferedReader in;
    PrintWriter out;
    String username;

    public ClientHandler(Socket socket) { this.socket = socket; }

    void send(String line) {
        try {
            synchronized (out) {
                out.print(line + "\r\n"); // CRLF
                out.flush();
            }
        } catch (Exception ignored) {}
    }

    @Override public void run() {
        try {
            in  = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), false);

            String line;
            while ((line = in.readLine()) != null) {
                handle(line.trim());
            }
        } catch (IOException ignored) {
        } finally {
            try { socket.close(); } catch (IOException ignored) {}
            ServerMain.removeClient(username);
        }
    }

    private void handle(String line) {
        if (line == null || line.isEmpty()) return;
        System.out.println("[RX " + (username==null?"null":username) + "] " + line);

        String[] p = line.split("\\|");
        String cmd = p[0];

        switch (cmd) {
            case "REGISTER":
                if (p.length >= 2) { username = p[1].trim(); System.out.println("[REGISTER] " + username); ServerMain.register(username, this); }
                break;
            case "INVITE":
                if (p.length >= 2) { ServerMain.invite(username, p[1].trim()); }
                break;
            case "INVITE_RESPONSE":
                if (p.length >= 3) { ServerMain.inviteResponse(username, p[1].trim(), "ACCEPT".equalsIgnoreCase(p[2])); }
                break;
            case "MOVE":
                if (p.length >= 3) { ServerMain.move(username, Integer.parseInt(p[1]), Integer.parseInt(p[2])); }
                break;
            case "REMATCH_OFFER":
                if (p.length >= 2) { ServerMain.rematchOffer(username, Integer.parseInt(p[1])); }
                break;
            case "REMATCH_RESPONSE":
                if (p.length >= 3) { ServerMain.rematchResponse(username, Integer.parseInt(p[1]), "ACCEPT".equalsIgnoreCase(p[2])); }
                break;
            case "DISCONNECT":
                try { socket.close(); } catch (IOException ignored) {}
                break;
            default:
                send("ERROR|Unknown command");
        }
    }
}
