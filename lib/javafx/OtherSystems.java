import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Makes javafx.other-systems.jar: what JavaFX has for Linux and Mac and not for Windows. The rest of JavaFX is the same
 * on every system, so one game jar runs on all of them. Only needed when JavaFX is replaced by a newer version:
 *
 * <pre>java lib/javafx/OtherSystems.java FOLDER</pre>
 *
 * FOLDER holds the files javafx-graphics and javafx-media of Maven Central with the classifiers linux, mac and
 * mac-aarch64. Apple's two processors use the same file names, so each pair becomes one universal file, which macOS
 * reads on both.
 */
public class OtherSystems {

    private static final int UNIVERSAL = 0xCAFEBABE;
    /** Where a part of a universal file may begin: at a multiple of 2^14, the largest page of a Mac. */
    private static final int ALIGN = 14;

    public static void main(String[] args) throws IOException {
        Path from = Path.of(args[0]);
        Path here = Path.of("lib", "javafx");
        Map<String, byte[]> windows = new TreeMap<>();
        Map<String, byte[]> result = new TreeMap<>();
        for (String module : new String[]{"graphics", "media"}) {
            read(here.resolve("javafx." + module + ".jar"), windows);
            read(find(from, module, "linux"), result);
            Map<String, byte[]> intel = new TreeMap<>();
            Map<String, byte[]> apple = new TreeMap<>();
            read(find(from, module, "mac"), intel);
            read(find(from, module, "mac-aarch64"), apple);
            for (Map.Entry<String, byte[]> e : intel.entrySet()) {
                boolean library = e.getKey().endsWith(".dylib");
                result.put(e.getKey(), library ? join(e.getValue(), apple.get(e.getKey())) : e.getValue());
            }
        }
        result.keySet().removeIf(n -> windows.containsKey(n) || n.endsWith("javafx-swt.jar"));
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(here.resolve("javafx.other-systems.jar")))) {
            for (Map.Entry<String, byte[]> e : result.entrySet()) {
                ZipEntry entry = new ZipEntry(e.getKey());
                entry.setTime(0);
                out.putNextEntry(entry);
                ((OutputStream) out).write(e.getValue());
            }
        }
        System.out.println(result.size() + " files for Linux and Mac");
    }

    private static Path find(Path folder, String module, String system) throws IOException {
        try (var files = Files.list(folder)) {
            return files.filter(f -> f.getFileName().toString().matches("javafx-" + module + "-[0-9.]+-" + system
                    + "\\.jar")).findFirst().orElseThrow(() -> new IOException("no " + module + " for " + system));
        }
    }

    private static void read(Path jar, Map<String, byte[]> into) throws IOException {
        try (JarFile file = new JarFile(jar.toFile())) {
            for (Enumeration<JarEntry> all = file.entries(); all.hasMoreElements(); ) {
                JarEntry e = all.nextElement();
                if (!e.isDirectory() && !e.getName().startsWith("META-INF") && !e.getName().equals("module-info.class")) {
                    into.put(e.getName(), file.getInputStream(e).readAllBytes());
                }
            }
        }
    }

    /** One universal file of libraries for different processors: a table of where each begins, then the libraries. */
    private static byte[] join(byte[]... libraries) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(UNIVERSAL);
        out.writeInt(libraries.length);
        int[] at = new int[libraries.length];
        int next = 8 + 20 * libraries.length;
        for (int i = 0; i < libraries.length; i++) {
            at[i] = next + (1 << ALIGN) - 1 >> ALIGN << ALIGN;
            next = at[i] + libraries[i].length;
            // the kind of processor is in the library itself, after its first four bytes, in little endian
            out.writeInt(Integer.reverseBytes(ByteBuffer.wrap(libraries[i]).getInt(4)));
            out.writeInt(Integer.reverseBytes(ByteBuffer.wrap(libraries[i]).getInt(8)));
            out.writeInt(at[i]);
            out.writeInt(libraries[i].length);
            out.writeInt(ALIGN);
        }
        for (int i = 0; i < libraries.length; i++) {
            out.write(new byte[at[i] - out.size()]);
            out.write(libraries[i]);
        }
        return bytes.toByteArray();
    }
}
