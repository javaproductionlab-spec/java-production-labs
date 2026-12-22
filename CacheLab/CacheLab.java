import java.util.LinkedHashMap;
import java.util.Map;

public class CacheLab {
    static final int LIMIT = 100, BYTES = 1024;

    static void run(boolean bounded) {
        var cache = new LinkedHashMap<Integer, byte[]>(128, 0.75f, true) {
            @Override protected boolean removeEldestEntry(Map.Entry<Integer, byte[]> eldest) {
                return bounded && size() > LIMIT;
            }
        };
        for (int id = 0; id < 5000; id++) {
            cache.put(id, new byte[BYTES]);
            if ((id + 1) % 1000 == 0) {
                System.out.printf("%s requests=%d entries=%d payloadKiB=%d%n",
                    bounded ? "LRU" : "unbounded", id + 1, cache.size(),
                    cache.size() * BYTES / 1024);
            }
        }
        if (cache.size() != (bounded ? LIMIT : 5000)) throw new AssertionError();
        if (bounded) {
            cache.get(4900);
            cache.put(5000, new byte[BYTES]);
            if (!cache.containsKey(4900) || cache.containsKey(4901)) throw new AssertionError();
        }
    }
    public static void main(String[] args) { run(false); run(true); }
}
