# LetsPaint - LAN Collaborative Whiteboard

LetsPaint is a desktop whiteboard written in **Java Swing**. Several computers on the same network connect to one server and draw on a shared board, and every stroke appears on all screens in real time.

## Features
- Pencil, Line, Rectangle, Circle and Eraser tools
- Colour picker and adjustable brush size
- Clear board (clears it for everyone)
- Multiple users at the same time, with a live "Users online" count
- Late joiners see the existing drawing
- Error handling for a wrong port, a port already in use, a failed connection and a lost connection
- Windows installer with its own name, logo and icon

## Download (Windows)
Get the installer from the [Releases page](https://github.com/sssimransingh26-bit/LAN-Whiteboard-LetsPaint/releases/latest):
**LetsPaint-1.0.exe**

Run it, finish the setup, then open **LetsPaint** from the Start menu or the desktop shortcut. Java is bundled, so you don't need to install it.

## How to use
1. **Host:** open LetsPaint, choose **Host (start server)**, keep port `5000`. The dialog shows your IP address.
2. **Join:** on another computer (or a second copy of the app on the same PC), open LetsPaint, choose **Join**, enter the host's IP and the port.
   - On one computer, use `localhost` as the IP.
3. Draw. Everything appears on all connected screens.

If joining fails across two computers: put both on the same Wi-Fi (a phone hotspot works if the college network blocks it), set the network to *Private*, and allow Java/LetsPaint through Windows Firewall.

## Run from source
Needs JDK 17 or newer.

    javac Server.java Whiteboard.java
    java Whiteboard

## How it works
- `Server.java` listens on a port using `ServerSocket`. Each client gets its own thread. Every drawing message a client sends is forwarded to all clients, and the server keeps a history so new users see the current board.
- `Whiteboard.java` is the Swing client: the Host/Join dialog, the toolbar, the drawing panel, and a thread that listens for messages from the server.

Messages are plain text, one per line:

    PENCIL x1 y1 x2 y2 color size      small segment while dragging
    LINE / RECT / OVAL x1 y1 x2 y2 color size   sent when the mouse is released
    CLEAR                              wipes everyone's board
    USERS n                            server -> clients, number of users online

The eraser sends a white pencil segment.

## Build the installer
Needs JDK 17+ and WiX Toolset 3.x (which needs .NET Framework 3.5 enabled).

    javac Server.java Whiteboard.java
    jar cfe Whiteboard.jar Whiteboard *.class
    mkdir input
    copy Whiteboard.jar input
    jpackage --type exe --name LetsPaint --input input --main-jar Whiteboard.jar --main-class Whiteboard --icon logo.ico --win-menu --win-shortcut --win-dir-chooser --app-version 1.0

## Concepts used
Inheritance, inner and anonymous classes, interfaces (`Runnable`, `ActionListener`), exception handling, collections (`ArrayList`), multithreading with `synchronized`, socket programming, AWT/Swing, event handling, and `static`/`final`.

## Project files
| File | Purpose |
|---|---|
| `Server.java` | Server: accepts clients and broadcasts drawing |
| `Whiteboard.java` | Client app, GUI and launcher |
| `logo.png`, `logo.ico` | Application logo and icon |

## Author
Simran Singh 
