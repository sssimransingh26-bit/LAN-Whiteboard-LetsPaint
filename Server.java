import java.io.*;
import java.net.*;
import java.util.*;

/**
 * Whiteboard server.
 * Every client connects here. Whatever a client draws is sent to the server,
 * and the server forwards it to all clients including the sender
 * The server also remembers every drawing command so late joiners see the
 * board.
 */
public class Server extends Thread {

    private final ServerSocket serverSocket;
    private final List<PrintWriter> clients = new ArrayList<>();
    private final List<String> history = new ArrayList<>();

    // Throws IOException if the port is already in use
    public Server(int port) throws IOException {// constructor
        serverSocket = new ServerSocket(port);
        setDaemon(true);// bg thread... do not keep jvm alive
    }

    @Override // override from parent class thread
    public void run() {
        try {
            while (true) {
                Socket socket = serverSocket.accept();
                Thread t = new Thread(() -> handleClient(socket));
                t.setDaemon(true);
                t.start();
            }
        } catch (IOException e) {
            System.out.println("Server stopped: " + e.getMessage());
        }
    }

    // One thread runs this method for each connected client
    private void handleClient(Socket socket) {
        PrintWriter out = null;// does not point to any object
        try {
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            out = new PrintWriter(socket.getOutputStream(), true);

            synchronized (this) {
                for (String old : history) { // send the existing drawing
                    out.println(old);
                }
                clients.add(out);// adds newly connected client to client list
                broadcast("USERS " + clients.size());
            }

            String line;
            while ((line = in.readLine()) != null) {// reads a line of text from input stream
                // Keep reading messages until the client disconnects or the input stream
                // reaches its end.
                synchronized (this) {
                    if (line.equals("CLEAR")) {
                        history.clear();
                    } else {
                        history.add(line);// If the message is not CLEAR, it is stored in drawing history
                    }
                    broadcast(line);
                }
            }
        } catch (IOException e) {
            // client disconnected unexpectedly - nothing to do
        } finally {
            synchronized (this) {
                if (out != null) {
                    clients.remove(out);// client is disconnected so remove
                    broadcast("USERS " + clients.size());
                }
            }
            try {
                socket.close();
            } catch (IOException ignored) {
                // ignored is simply the name of the exception variable. It indicates that the
                // exception is intentionally not used
            }
        }
    }

    // Must be called inside synchronized(this)
    private void broadcast(String message) {
        for (PrintWriter client : clients) {
            client.println(message);
        }
    }
}
