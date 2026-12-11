// Checks every method of the given classes with ASM's BasicVerifier (stack/locals consistency).
// Usage: java -cp asm*.jar;. Verify <jar> <class-entry>...
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.*;
import java.util.zip.*;

public class Verify {
    public static void main(String[] a) throws Exception {
        int bad = 0;
        try (ZipFile z = new ZipFile(a[0])) {
            for (int i = 1; i < a.length; i++) {
                ClassNode cn = new ClassNode();
                new ClassReader(z.getInputStream(z.getEntry(a[i])).readAllBytes()).accept(cn, 0);
                for (MethodNode m : cn.methods) {
                    try { new Analyzer<>(new BasicVerifier()).analyze(cn.name, m); }
                    catch (AnalyzerException e) { bad++; System.out.println("FAIL " + cn.name + "." + m.name + ": " + e.getMessage()); }
                }
                System.out.println("ok " + a[i] + " (" + cn.methods.size() + " methods, class v" + cn.version + ")");
            }
        }
        System.exit(bad == 0 ? 0 : 1);
    }
}
