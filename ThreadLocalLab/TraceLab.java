import java.util.concurrent.*;

public class TraceLab {
    private static final ThreadLocal<String> TRACE = new ThreadLocal<>();

    enum Mode { BROKEN, HAPPY_ONLY, FIXED }

    static String handle(Mode mode, String id, boolean fail) {
        if (id != null) TRACE.set(id);
        try {
            if (fail) throw new IllegalStateException("synthetic");
            String seen = TRACE.get();
            if (mode == Mode.HAPPY_ONLY) TRACE.remove();
            return seen;
        } finally {
            if (mode == Mode.FIXED) TRACE.remove();
        }
    }

    static int replay(Mode mode, boolean fail, int pairs) throws Exception {
        int stale = 0;
        try (var worker = Executors.newSingleThreadExecutor(
                Thread.ofPlatform().name("desk-1").factory())) {
            for (int i = 0; i < pairs; i++) {
                String id = "T" + (17 + 2 * i);
                var first = worker.submit(() -> handle(mode, id, fail));
                try {
                    String result = first.get();
                    if (fail || !id.equals(result)) throw new AssertionError("tagged");
                } catch (ExecutionException e) {
                    if (!fail || !(e.getCause() instanceof IllegalStateException)
                            || !"synthetic".equals(e.getCause().getMessage())) throw e;
                }
                var guest = worker.submit(() -> handle(mode, null, false));
                String seen = guest.get();
                if (seen != null && !id.equals(seen)) throw new AssertionError("unknown ID");
                if (seen != null) stale++;
                if (i == 0) System.out.printf("R17=%s R18=%s%n",
                        fail ? "error" : id, seen);
            }
        }
        System.out.printf("%s fail=%s stale=%d/%d%n", mode, fail, stale, pairs);
        return stale;
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("test")) {
            for (Mode m : Mode.values()) {
                for (boolean fail : new boolean[]{false, true}) {
                    int expected = m == Mode.BROKEN || (m == Mode.HAPPY_ONLY && fail) ? 100 : 0;
                    if (replay(m, fail, 100) != expected) throw new AssertionError(m);
                }
            }
            System.out.println("PASS 6 cases");
            return;
        }
        if (args.length != 2 || !(args[1].equals("ok") || args[1].equals("error")))
            throw new IllegalArgumentException("Use BROKEN|HAPPY_ONLY|FIXED ok|error or test");
        if (replay(Mode.valueOf(args[0]), args[1].equals("error"), 100) != 0)
            throw new AssertionError("Guest expected null");
    }
}
