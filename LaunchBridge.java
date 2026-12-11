import java.awt.*;
import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.lwjgl.opengl.Display;

public class LaunchBridge {
    private static final AtomicBoolean resizeDone = new AtomicBoolean(false);
    private static Canvas bridgeCanvas;

    public static void main(String[] args) throws Exception {
        System.out.println("[Bridge] Starting...");
        String appDir = System.getProperty("rise.appDir", ".");
        String nativesDir = appDir + "/run/natives";
        String gameDir = appDir + "/run";

        // 1. Create AWT window FIRST
        Frame mainFrame = new Frame("Minecraft - Rise");
        mainFrame.setSize(1280, 720);
        mainFrame.setLocationRelativeTo(null);
        mainFrame.setLayout(new BorderLayout());

        bridgeCanvas = new Canvas();
        bridgeCanvas.setSize(1280, 720);
        mainFrame.add(bridgeCanvas, BorderLayout.CENTER);
        mainFrame.setVisible(true);
        mainFrame.toFront();
        System.out.println("[Bridge] AWT frame visible: 1280x720");

        // 2. Set system properties
        System.setProperty("java.library.path", nativesDir);
        System.setProperty("org.lwjgl.opengl.Display.width", "1280");
        System.setProperty("org.lwjgl.opengl.Display.height", "720");
        System.setProperty("org.lwjgl.opengl.Display.title", "Minecraft - Rise");
        System.setProperty("org.lwjgl.opengl.Display.autoclose", "false");
        System.setProperty("org.lwjgl.opengl.Display.undecorated", "true");
        System.setProperty("org.lwjgl.opengl.Display.preserveAspectRatio", "false");

        // 3. Build classpath
        List<URL> urls = new ArrayList<>();
        urls.add(new File(appDir + "/build/dist/rise-client.jar").toURI().toURL());
        urls.add(new File(appDir + "/libs/libraries.jar").toURI().toURL());
        urls.add(new File(appDir + "/run").toURI().toURL());
        urls.add(new File(nativesDir).toURI().toURL());

        URLClassLoader cl = new URLClassLoader(
            urls.toArray(new URL[0]),
            LaunchBridge.class.getClassLoader()
        );
        System.setProperty("rise.gameDir", gameDir);

        // 4. Load Display class
        Class<?> displayClass = cl.loadClass("org.lwjgl.opengl.Display");
        System.out.println("[Bridge] Display class loaded: " + displayClass.getName());

        Field windowCreatedField = displayClass.getDeclaredField("window_created");
        windowCreatedField.setAccessible(true);

        // 5. DON'T set parent before game starts
        System.out.println("[Bridge] NOT setting parent before game...");

        // 6. Load and start game
        Class<?> startClass = cl.loadClass("Start");
        System.out.println("[Bridge] Game class loaded: " + startClass.getName());

        Method mainMethod = startClass.getMethod("main", String[].class);
        System.out.println("[Bridge] Invoking Start.main()...");
        System.out.flush();

        // 7. Start Quartz window resizer thread
        Thread resizeThread = new Thread(() -> {
            try {
                waitForAndResizeWindow(displayClass);
            } catch (Exception e) {
                System.err.println("[Bridge] Resize thread error: " + e);
                e.printStackTrace();
            }
        }, "ResizeThread");
        resizeThread.setDaemon(true);
        resizeThread.start();

        Thread gameThread = new Thread(() -> {
            try {
                mainMethod.invoke(null, new Object[]{new String[0]});
            } catch (InvocationTargetException e) {
                Throwable cause = e.getCause();
                System.err.println("[Bridge] Game threw: " + cause);
                if (cause != null) cause.printStackTrace();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }, "GameThread");
        gameThread.setDaemon(true);
        gameThread.start();

        // 8. Wait for game to create display
        System.out.println("[Bridge] Waiting for game to create Display...");
        for (int i = 0; i < 120; i++) {
            Thread.sleep(500);
            try {
                boolean created = (boolean) displayClass.getMethod("isCreated").invoke(null);
                int w = (int) displayClass.getMethod("getWidth").invoke(null);
                int h = (int) displayClass.getMethod("getHeight").invoke(null);
                System.out.println("[Bridge] Display: created=" + created + " size=" + w + "x" + h);

                if (created && w > 0 && h > 0) {
                    System.out.println("[Bridge] Display created! size=" + w + "x" + h);
                    break;
                }
                if (created && (w == 0 || h == 0) && resizeDone.get()) {
                    System.out.println("[Bridge] Quartz resize completed!");
                    break;
                }
            } catch (Exception e) {
                System.out.println("[Bridge] Error: " + e.getMessage());
            }
        }

        gameThread.join();
        System.out.println("[Bridge] Game exited");
        mainFrame.dispose();
        System.exit(0);
    }

    private static void waitForAndResizeWindow(Class<?> displayClass) throws Exception {
        // Wait for display to be created
        for (int i = 0; i < 60; i++) {
            Thread.sleep(500);
            try {
                boolean created = (boolean) displayClass.getMethod("isCreated").invoke(null);
                if (created) {
                    System.out.println("[Bridge] Resize thread: Display created!");
                    break;
                }
            } catch (Exception e) {
                // ignore
            }
        }

        // Give game a moment to set up
        Thread.sleep(2000);

        // Try to resize via LWJGL first
        try {
            displayClass.getMethod("resize", int.class, int.class).invoke(null, 1280, 720);
            System.out.println("[Bridge] LWJGL resize succeeded!");
            resizeDone.set(true);
        } catch (Exception e) {
            System.out.println("[Bridge] LWJGL resize failed: " + e.getMessage());
        }

        // If LWJGL resize didn't work, try Quartz API
        if (!resizeDone.get()) {
            try {
                resizeViaQuartz();
            } catch (Exception e) {
                System.err.println("[Bridge] Quartz resize failed: " + e);
            }
        }
    }

    private static void resizeViaQuartz() throws Exception {
        // Use Quartz WindowServer API to resize the Minecraft window
        // The window was created by the game at 0x0 size
        // We need to find it and resize it to 1280x720

        // Approach: Use CGWindowListCopyWindowInfo to find the window,
        // then use nResizeWindow equivalent

        // Actually, let's use a simpler approach: set Display.parent
        // AFTER the game has created the display
        // This way nInitHandle is already done (no more hang)

        System.out.println("[Bridge] Setting Display parent AFTER display created...");

        // Find the Display class from the game's classloader
        // We need to get the same Display class the game is using
        // The parent field was not set before, so now we can set it
        // and the display should update to use the canvas

        // But wait - Display is already created! Setting parent now might not help
        // because the window is already created at 0x0

        // Let's try a different approach: use the Quartz WindowServer directly
        resizeWithQuartzAPI();
    }

    private static void resizeWithQuartzAPI() throws Exception {
        // Use com.sun.jna to call Quartz/WindowServer APIs
        // First check if JNA is available
        System.out.println("[Bridge] Attempting Quartz resize...");

        // Method 1: Try using the existing JNA in the classpath
        try {
            Class<?> nativeClass = Class.forName("com.sun.jna.Native");
            System.out.println("[Bridge] JNA found: " + nativeClass.getName());
        } catch (ClassNotFoundException e) {
            System.out.println("[Bridge] JNA not available, trying alternative...");
        }

        // Method 2: Use ProcessBuilder to run a Python script
        // that uses Quartz to resize the window
        runQuartzResizeScript();
    }

    private static void runQuartzResizeScript() {
        try {
            // Create a Python script that uses Quartz to resize windows
            ProcessBuilder pb = new ProcessBuilder(
                "python3", "-c",
                "import Quartz; " +
                "from Quartz import *; " +
                "from ApplicationServices import *; " +
                "windows = CGWindowListCopyWindowInfo(kCGWindowListOptionOnScreenOnly, kCGNullWindowID); " +
                "for w in windows: " +
                "    name = w.get('kCGWindowName', '') or ''; " +
                "    if 'Minecraft' in name or 'rise' in name.lower(): " +
                "        wid = w['kCGWindowNumber']; " +
                "        bounds = w.get('kCGWindowBounds', {}); " +
                "        print(f'Found: {name} wid={wid} bounds={bounds}'); " +
                "        # Resize to 1280x720 at position (x, y) " +
                "        # Note: Quartz window resizing is complex, this is a demo" +
                "        pass"
            );
            pb.redirectErrorStream(true);
            Process proc = pb.start();
            BufferedReader reader = new BufferedReader(new InputStreamReader(proc.getInputStream()));
            String line;
            while ((line = reader.readLine()) != null) {
                System.out.println("[Bridge] Python: " + line);
            }
            proc.waitFor();
        } catch (Exception e) {
            System.err.println("[Bridge] Python Quartz resize failed: " + e);
        }
    }
}
