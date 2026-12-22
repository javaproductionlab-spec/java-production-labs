import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;

public class LruQuiz {
    public static void main(String[] args) {
        // true means a successful read moves the key to the most recent end.
        var cache = new LinkedHashMap<String, Integer>(4, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Integer> eldest) {
                // Called after a new entry arrives. Return true to remove the first key.
                if (size() > 3) System.out.println("During insert: " + keySet());
                return size() > 3;
            }
        };
        cache.put("A", 1);
        cache.put("B", 2);
        cache.put("C", 3);
        System.out.println("Start: " + cache.keySet());
        cache.get("A");
        System.out.println("After reading A: " + cache.keySet());
        cache.put("D", 4);
        System.out.println("After adding D: " + cache.keySet());
        if (!List.copyOf(cache.keySet()).equals(List.of("C", "A", "D"))) {
            throw new AssertionError("Expected [C, A, D]");
        }
    }
}
