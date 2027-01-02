import com.metrowin.keyboard.engine.*;
import com.sun.management.ThreadMXBean;
import java.io.*;
import java.lang.management.ManagementFactory;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;

/** Desktop JVM probe. Run from the repository root with compiled debug classes and kotlin-stdlib. */
public final class EngineProbe {
    private static final ThreadMXBean bean = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
    private static volatile int checksum;
    private static final Path assets = Path.of("app/src/main/assets");

    interface Work { int run() throws IOException; }

    static void measure(String label, int repetitions, Work work) throws IOException {
        long[] times = new long[9], bytes = new long[9];
        for (int trial = -4; trial < times.length; trial++) {
            long startBytes = bean.getCurrentThreadAllocatedBytes();
            long start = System.nanoTime();
            int sum = 0;
            for (int i = 0; i < repetitions; i++) sum = 31 * sum + work.run();
            long ns = System.nanoTime() - start;
            long allocated = bean.getCurrentThreadAllocatedBytes() - startBytes;
            checksum = sum;
            if (trial >= 0) {
                times[trial] = ns / repetitions;
                bytes[trial] = allocated / repetitions;
            }
        }
        Arrays.sort(times);
        Arrays.sort(bytes);
        System.out.printf(Locale.ROOT, "%s median_us=%.2f allocated_bytes=%d checksum=%d%n",
            label, times[4] / 1000.0, bytes[4], checksum);
    }

    public static void main(String[] args) throws IOException {
        if (!bean.isThreadAllocatedMemorySupported()) throw new UnsupportedOperationException();
        bean.setThreadAllocatedMemoryEnabled(true);
        for (String id : List.of("en", "es")) {
            String data = Files.readString(assets.resolve("dictionaries/" + id + ".txt"));
            Locale locale = Locale.forLanguageTag(id);
            measure(id + " parse+firstTop", 1, () -> {
                var dictionary = WordDictionary.Companion.parse(new BufferedReader(new StringReader(data)),
                    locale, 400000, ExtendedLexicon.Companion.getEMPTY(), GermanGrammar.Companion.getEMPTY());
                return dictionary.top(24, word -> false).hashCode();
            });
        }
        try (FileChannel file = FileChannel.open(assets.resolve("ja/core.mwj"))) {
            var core = new JaDictionary(file.map(FileChannel.MapMode.READ_ONLY, 0, file.size()));
            var converter = new JaConverter(core, List.of(core));
            for (String reading : List.of("はし", "にほんご", "きょうはいいてんきです")) {
                measure(reading, 1000, () -> converter.convert(reading, 9, false, null).toString().hashCode());
            }
        }
    }
}
