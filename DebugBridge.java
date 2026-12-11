import java.awt.*;
import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.LWJGLException;
import org.lwjgl.opengl.Display;

public class DebugBridge {
    public static void main(String[] args) throws Exception {
        System.out.println("[Bridge] Starting...");
        String appDir = System.getProperty("rise.appDir", ".");
        String nativesDir = appDir + "/run/natives";
        String gameDir = appDir + "/run";

        System.out.println("[Bridge] AWT Toolkit: " + Toolkit.getDefaultToolkit());
        System.out.println("[Bridge] EDT: " + EventQueue.isDispatchThread());

        Frame mainFrame = new Frame("Minecraft - Rise");
        mainFrame.setSize(1280, 720);
        mainFrame.setLocationRelativeTo(null);
        mainFrame.setLayout(new BorderLayout());

        Canvas canvas = new Canvas();
        canvas.setSize(1280, 720);
        mainFrame.add(canvas, BorderLayout.CENTER);
        mainFrame.setVisible(true);
        System.out.println("[Bridge] AWT frame visible");

        Thread.sleep(500);
        System.out.println("[Bridge] Canvas displayable: " + canvas.isDisplayable());
        System.out.println("[Bridge] Canvas size: " + canvas.getSize());
        System.out.flush();

        System.setProperty("java.library.path", nativesDir);
        System.setProperty("org.lwjgl.opengl.Display.width", "1280");
        System.setProperty("org.lwjgl.opengl.Display.height", "720");

        List<URL> urls = new ArrayList<>();
        urls.add(new File(appDir + "/build/dist/rise-client.jar").toURI().toURL());
        urls.add(new File(appDir + "/libs/libraries.jar").toURI().toURL());
        urls.add(new File(appDir + "/run").toURI().toURL());
        urls.add(new File(nativesDir).toURI().toURL());

        URLClassLoader cl = new URLClassLoader(
            urls.toArray(new URL[0]),
            DebugBridge.class.getClassLoader()
        );
        System.setProperty("rise.gameDir", gameDir);

        Class<?> startClass = cl.loadClass("Start");
        System.out.println("[Bridge] Game class loaded: " + startClass.getName());

        try {
            Display.setParent(canvas);
            System.out.println("[Bridge] Display parent set successfully");
        } catch (LWJGLException e) {
            System.err.println("[Bridge] Failed to set display parent: " + e.getMessage());
            e.printStackTrace();
        }
        System.out.flush();

        // Also try to create the display ourselves
        try {
            System.out.println("[Bridge] Calling Display.create()...");
            Display.create();
            System.out.println("[Bridge] Display created! Width=" + Display.getWidth() + " Height=" + Display.getHeight());
            System.out.println("[Bridge] Display parent: " + Display.class.getDeclaredField("parent").get(null));
            System.out.flush();
        } catch (Exception e) {
            System.err.println("[Bridge] Display.create() failed: " + e.getMessage());
            e.printStackTrace();
        }

        Method mainMethod = startClass.getMethod("main", String[].class);
        System.out.println("[Bridge] Invoking Start.main()...");
        System.out.flush();

        mainMethod.invoke(null, new Object[]{new String[0]});

        System.out.println("[Bridge] Game exited");
        mainFrame.dispose();
        System.exit(0);
    }
}
