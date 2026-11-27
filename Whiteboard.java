import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;

/**
 * LAN Whiteboard .
 * Message format sent over the network (one line each):
 *   SHAPE x1 y1 x2 y2 color size     SHAPE = PENCIL, LINE, RECT OR OVAL
 *   CLEAR
 *   USERS n                          (server -> clients only)
 * The eraser is just a white pencil.
 */


public class Whiteboard extends JFrame {

    static final String APP_NAME = "LetsPaint";
    static final int W = 1000, H = 650;

    private final BufferedImage image = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
    private final BoardPanel board = new BoardPanel();//custom drawing area. It is an object of your inner class BoardPanel
    private final JLabel status = new JLabel("Users online: 1");//display text on gui
    private final JSpinner sizeSpinner = new JSpinner(new SpinnerNumberModel(3, 1, 40, 1));//allow user to sleect brush size(ini,min,max,inc/dec step)

    private String tool = "PENCIL";
    private Color color = Color.BLACK;
    private PrintWriter out;
    private boolean connected = true;

    // ----------------------------------------------------------------
    public static void main(String[] args) {
        SwingUtilities.invokeLater(Whiteboard::start);//SwingUtilities.invokeLater(() -> Whiteboard.start());
        //to ensure that your Whiteboard GUI is initialized on the Event Dispatch Thread rather than directly on the main thread.
        //SwingUtilities is a utility class provided by Java Swing. It provides methods to perform Swing GUI operations safely.
        // invokelater schedules the given task to execute on the Event Dispatch Thread (EDT).
        //EDT stands for Event Dispatch Thread. It handles GUI events and Swing component updates.
    }

    // Shows the Host/Join menu until a connection works
    static void start() {
        String[] options = {"Host (start server)", "Join", "Exit"};
        while (true) {//JOptionPane is a Swing class used to display dialog boxes
            int choice = JOptionPane.showOptionDialog(
                    null,//no parent window
                    "Host a new board, or join one on your network?",
                    APP_NAME, 
                    JOptionPane.DEFAULT_OPTION, 
                    JOptionPane.QUESTION_MESSAGE,
                    new ImageIcon(makeIcon(48)), options, options[0]);

            if (choice == 2 || choice == JOptionPane.CLOSED_OPTION) {
                System.exit(0);
            }
            try {
                Socket socket;
                if (choice == 0) {
                    int port = askPort();
                    new Server(port).start();//starts a new thread

                    JOptionPane.showMessageDialog(null,
                            "Server running.\nOther computers should join with IP: "
                            + InetAddress.getLocalHost().getHostAddress()// InetAddress.getLocalHost() Gets the local computer's network address information  .getHostAddress()  Returns the IP address as a String.
                             + "\nPort: " + port);

                    socket = new Socket("localhost", port);//connects the local client to the server
                } 

                else {//Asks the user for the server's IP address.
                    String ip = JOptionPane.showInputDialog(null, "Server IP address:", "localhost");
                    if (ip == null) continue;//user cancels the dialog, the loop starts again.
                    int port = askPort();
                    socket = new Socket();
                    socket.connect(new InetSocketAddress(ip.trim(), port), 3000);
                    // 3000 timeout of 3 sec before failimg 
                    //ip.trim() removes unnecessary spaces.
                    //InetSocketAddress combines the server IP address and port.   
                }

                new Whiteboard(socket).setVisible(true);
                return;

            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(null, "Port must be a number between 1 and 65535.");
            } catch (BindException e) {
                JOptionPane.showMessageDialog(null, "That port is already in use. Try another port.");
            } catch (IOException e) {
                JOptionPane.showMessageDialog(null, "Could not connect: " + e.getMessage());
            }
        }
    }

    static int askPort() {
        String text = JOptionPane.showInputDialog(null, "Port number:", "5000");
        if (text == null) throw new NumberFormatException();
        int port = Integer.parseInt(text.trim());//type conversion string to int
        if (port < 1 || port > 65535) throw new NumberFormatException();
        return port;
    }

    // ---------------------------------------------------------------- window
    Whiteboard(Socket socket) throws IOException {//constructor
        super(APP_NAME + " - LAN Whiteboard");//calss parent class constructor that is  jframe 
        out = new PrintWriter(socket.getOutputStream(), true);// send ,sg to server
        BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));//recieve msg from server

        clearImage();
        setIconImage(makeIcon(64));
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        // toolbar
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);//Prevents the toolbar from being dragged away from its position.
        ButtonGroup group = new ButtonGroup();//Groups toggle buttons so that only one drawing tool can be selected at a time.
        String[][] tools = {{"Pencil", "PENCIL"}, {"Line", "LINE"}, {"Rectangle", "RECT"},
                {"Circle", "OVAL"}, {"Eraser", "ERASER"}};

        for (String[] t : tools) {
            JToggleButton b = new JToggleButton(t[0]);
            b.addActionListener(e -> tool = t[1]);
            group.add(b);
            bar.add(b);//display in toolbar
            if (t[1].equals("PENCIL")) b.setSelected(true);//initially pencil is default 
        }

        bar.addSeparator();

        JButton colorBtn = new JButton("Color");
        colorBtn.addActionListener(e -> {
            Color c = JColorChooser.showDialog(this, "Pick a color", color);
            if (c != null) {
                color = c;
                colorBtn.setForeground(c);// button ka color change hua h
            }
        });

        bar.add(colorBtn);//Adds the Color button visually to the toolbar.
        bar.add(new JLabel("  Size: "));
        bar.add(sizeSpinner);

        bar.addSeparator();

        JButton clearBtn = new JButton("Clear board");
        clearBtn.addActionListener(e -> send("CLEAR"));
        bar.add(clearBtn);

        bar.addSeparator();

        bar.add(status);

        add(bar, BorderLayout.NORTH);
        add(new JScrollPane(board), BorderLayout.CENTER);//JScrollPane is a Swing component that provides scrolling functionality around another component.
        pack();//pack() automatically adjusts the window size according to the preferred sizes of its components.
        setSize(Math.min(getWidth(), 1100), Math.min(getHeight(), 760));
        setLocationRelativeTo(null);//center null because position not relatie to anything just center

        // thread that listens to the server
        Thread reader = new Thread(() -> {
            try {
                String line;
                while ((line = in.readLine()) != null) {
                    final String msg = line;
                    SwingUtilities.invokeLater(() -> apply(msg));
                }
            } catch (IOException e) {
                // fall through to "disconnected"
            }
            SwingUtilities.invokeLater(this::connectionLost);
        });
        reader.setDaemon(true);
        reader.start();
    }

    private void connectionLost() {
        connected = false;
        status.setText("DISCONNECTED");
        JOptionPane.showMessageDialog(this, "Connection to the server was lost.\n"
                + "You can still look at the board, but drawing is disabled.");
    }

    // ---------------------------------------------------------------- network
    private void send(String message) {
        if (!connected) return;
        out.println(message);
        if (out.checkError()) {
            connectionLost();
        }
    }

    // Draws a received message onto the image
    private void apply(String msg) {
        try {
            String[] p = msg.split(" ");
            switch (p[0]) {
                case "CLEAR":
                    clearImage();
                    break;
                case "USERS":
                    status.setText("Users online: " + p[1]);
                    break;
                default:
                    int x1 = Integer.parseInt(p[1]), y1 = Integer.parseInt(p[2]);
                    int x2 = Integer.parseInt(p[3]), y2 = Integer.parseInt(p[4]);
                    Color c = new Color(Integer.parseInt(p[5]));
                    int size = Integer.parseInt(p[6]);
                    Graphics2D g = image.createGraphics();
                    drawShape(g, p[0], x1, y1, x2, y2, c, size);
                    g.dispose();
            }
        } catch (Exception e) {
            System.out.println("Ignored bad message: " + msg);
        }
        board.repaint();
    }

    // ---------------------------------------------------------------- drawing
    static void drawShape(Graphics2D g, String type, int x1, int y1, int x2, int y2, Color c, int size) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(c);
        g.setStroke(new BasicStroke(size, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        int x = Math.min(x1, x2), y = Math.min(y1, y2);
        int w = Math.abs(x2 - x1), h = Math.abs(y2 - y1);
        switch (type) {
            case "PENCIL":
            case "LINE":
                g.drawLine(x1, y1, x2, y2);
                break;
            case "RECT":
                g.drawRect(x, y, w, h);
                break;
            case "OVAL":
                g.drawOval(x, y, w, h);
                break;
        }
    }

    private void clearImage() {
        Graphics2D g = image.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, W, H);
        g.dispose();
    }

    private String colorText(Color c) {
        return String.valueOf(c.getRGB() & 0xFFFFFF);
    }

    // The area where we draw
    private class BoardPanel extends JPanel {
        int startX, startY, lastX, lastY, endX, endY;
        boolean dragging = false;

        BoardPanel() {
            setPreferredSize(new Dimension(W, H));
            setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));

            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    startX = lastX = endX = e.getX();
                    startY = lastY = endY = e.getY();
                    dragging = true;
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    if (!dragging) return;

                    int size = (Integer) sizeSpinner.getValue();

                    if (tool.equals("PENCIL")) {
                        send("PENCIL " + lastX + " " + lastY + " " + e.getX() + " " + e.getY()
                                + " " + colorText(color) + " " + size);
                        lastX = e.getX();
                        lastY = e.getY();
                    } else if (tool.equals("ERASER")) {
                        send("PENCIL " + lastX + " " + lastY + " " + e.getX() + " " + e.getY()
                                + " 16777215 " + (size * 4));
                        lastX = e.getX();
                        lastY = e.getY();
                    } else {
                        endX = e.getX();   // shapes: just show a preview
                        endY = e.getY();
                        repaint();
                    }
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    if (!dragging) return;
                    dragging = false;
                    if (tool.equals("LINE") || tool.equals("RECT") || tool.equals("OVAL")) {
                        int size = (Integer) sizeSpinner.getValue();
                        send(tool + " " + startX + " " + startY + " " + e.getX() + " " + e.getY()
                                + " " + colorText(color) + " " + size);
                    }
                    repaint();
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            g.drawImage(image, 0, 0, null);
            // preview of the shape being dragged (only on this computer)
            if (dragging && (tool.equals("LINE") || tool.equals("RECT") || tool.equals("OVAL"))) {
                drawShape((Graphics2D) g.create(), tool, startX, startY, endX, endY,
                        color, (Integer) sizeSpinner.getValue());
            }
        }
    }

    // ---------------------------------------------------------------- logo / icone
    static BufferedImage makeIcon(int s) {
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(30, 100, 220));
        g.fillRoundRect(0, 0, s, s, s / 4, s / 4);
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(s / 8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(s / 4, s * 3 / 4, s * 3 / 4, s / 4);
        g.setColor(new Color(255, 200, 0));
        g.fillOval(s / 5, s * 11 / 16, s / 6, s / 6);
        g.dispose();
        return img;
    }
}
