import java.io.*;
import java.util.*;
import java.util.zip.*;

// 模拟真实 Forge：classpath = mod jar + MC/Forge 运行时库（不含 libraries.jar）。
// 用当前 JVM 的 system classloader 加载，等价于 LaunchClassLoader 的父加载器能看到的范围。
public class VerifyIso2 {
    public static void main(String[] a) throws Exception {
        File jar = new File(a[0]);
        ZipFile z = new ZipFile(jar);
        int ok=0, miss=0, other=0;
        List<String> missing = new ArrayList<>();
        Enumeration<? extends ZipEntry> en = z.entries();
        while (en.hasMoreElements()) {
            ZipEntry e = en.nextElement();
            String n = e.getName();
            if (!n.endsWith(".class")) continue;
            String cn = n.substring(0, n.length()-6).replace('/', '.');
            try {
                Class<?> c = Class.forName(cn, false, VerifyIso2.class.getClassLoader());
                ok++;
            } catch (ClassNotFoundException ex) {
                miss++; if (missing.size()<40) missing.add(cn);
            } catch (NoClassDefFoundError ex) {
                miss++; if (missing.size()<40) missing.add(cn+" <- "+ex.getMessage());
            } catch (Throwable t) {
                other++;
            }
        }
        System.out.println("ok="+ok+" missing="+miss+" other="+other);
        for (String m : missing) System.out.println("MISSING "+m);
    }
}
