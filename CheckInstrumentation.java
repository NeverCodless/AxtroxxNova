import java.lang.instrument.*;
import java.lang.reflect.*;

public class CheckInstrumentation {
    public static void main(String[] args) throws Exception {
        System.out.println("Checking Instrumentation availability...");

        // Method 1: Try the old field
        try {
            Field field = Instrumentation.class.getDeclaredField("theInstrumentation");
            field.setAccessible(true);
            Instrumentation inst = (Instrumentation) field.get(null);
            System.out.println("Found via theInstrumentation field: " + inst);
        } catch (NoSuchFieldException e) {
            System.out.println("theInstrumentation field not found");
        }

        // Method 2: Try to find it through JVM internal APIs
        try {
            Class<?> jvmClass = Class.forName("sun.instrument.InstrumentationImpl");
            Field field = jvmClass.getDeclaredField("theInstrumentation");
            field.setAccessible(true);
            Object inst = field.get(null);
            System.out.println("Found via InstrumentationImpl: " + inst);
        } catch (Exception e) {
            System.out.println("InstrumentationImpl not accessible: " + e.getMessage());
        }

        // Method 3: List all static fields of Instrumentation
        System.out.println("\nInstrumentation class fields:");
        for (Field f : Instrumentation.class.getDeclaredFields()) {
            System.out.println("  " + f.getName() + " : " + f.getType().getName());
        }

        // Method 4: Try to find it via Unsafe
        try {
            Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
            Field unsafeField = unsafeClass.getDeclaredField("theUnsafe");
            unsafeField.setAccessible(true);
            Object unsafe = unsafeField.get(null);
            // Try to find InstrumentationImpl
            Class<?> implClass = Class.forName("sun.instrument.InstrumentationImpl");
            // It's a singleton, try to find it
            System.out.println("InstrumentationImpl class: " + implClass);
            for (Field f : implClass.getDeclaredFields()) {
                System.out.println("  " + f.getName() + " : " + f.getType().getName());
            }
        } catch (Exception e) {
            System.out.println("Unsafe approach failed: " + e.getMessage());
        }
    }
}
