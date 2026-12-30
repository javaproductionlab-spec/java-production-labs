import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

// Educational in-memory simulation. The IDs of distinct accounts must be unique.
public class TransferLab {
    static final class Account {
        final int id;
        int balance;
        Account(int id, int balance) { this.id = id; this.balance = balance; }
    }
    static void require(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }

    static boolean move(Account from, Account to, int amount) {
        if (amount <= 0) throw new IllegalArgumentException("Positive amount required");
        if (from.balance < amount) return false;
        int credit = Math.addExact(to.balance, amount); // check overflow before mutation
        from.balance -= amount;
        to.balance = credit;
        return true;
    }

    // Lab-only gate forces the bad interleaving on the first pair of transfers.
    // In production, the same interleaving is possible without any gate.
    static boolean broken(Account from, Account to, int amount, CountDownLatch gate)
            throws InterruptedException {
        synchronized (from) {
            if (gate != null) {
                gate.countDown();
                gate.await();
            }
            synchronized (to) {
                return move(from, to, amount);
            }
        }
    }

    static boolean fixed(Account from, Account to, int amount) {
        if (from == to || from.id == to.id)
            throw new IllegalArgumentException("Distinct accounts with unique ids required");
        Account first = from.id < to.id ? from : to;
        Account second = first == from ? to : from;
        synchronized (first) {
            synchronized (second) {
                return move(from, to, amount);
            }
        }
    }

    static Thread worker(String name, Account from, Account to, boolean fixed,
                         CountDownLatch gate, AtomicInteger completed) {
        Thread t = new Thread(() -> {
            try {
                for (int i = 0; i < 100; i++) {
                    boolean ok = fixed ? fixed(from, to, 1)
                        : broken(from, to, 1, i == 0 ? gate : null);
                    require(ok, "Unexpected insufficient funds");
                    completed.incrementAndGet();
                }
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }, name);
        t.setDaemon(true); // lets broken lab exit after capturing deadlock evidence
        return t;
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1 || !(args[0].equals("broken") || args[0].equals("fixed"))) {
            System.err.println("Run: java TransferLab.java broken|fixed");
            System.exit(2);
        }
        boolean safe = args[0].equals("fixed");
        var a = new Account(1,1000);
        var b = new Account(2,1000);
        var count = new AtomicInteger();
        var gate = new CountDownLatch(2);
        Thread maya = worker("Maya-worker",a,b,safe,gate,count);
        Thread ben = worker("Ben-worker",b,a,safe,gate,count);
        var mx = ManagementFactory.getThreadMXBean();
        maya.start();
        ben.start();
        if (!safe) {
            long deadline = System.nanoTime() + 5_000_000_000L;
            long[] cycle = null;
            while (System.nanoTime() < deadline) {
                cycle = mx.findDeadlockedThreads();
                if (cycle != null) break;
                Thread.sleep(10);
            }
            require(cycle != null && cycle.length == 2, "Expected two-worker cycle");
            System.out.println("Deadlocked threads: " + cycle.length);
            for (ThreadInfo info : mx.getThreadInfo(cycle, 20)) {
                System.out.println(info.getThreadName() + " | " + info.getThreadState()
                      + " | waiting for lock owned by " + info.getLockOwnerName());
                for (StackTraceElement frame : info.getStackTrace()) {
                    if (frame.getMethodName().equals("broken")) {
                        System.out.println("  at " + frame);
                        break;
                    }
                }
            }
            System.out.println("Completed transfers: " + count.get());
            require(count.get() == 0, "No transfer could finish");
            return;
        }
        maya.join(5000);
        ben.join(5000);
        require(!maya.isAlive() && !ben.isAlive(), "Workers did not finish");
        require(mx.findDeadlockedThreads() == null, "Unexpected deadlock");
        require(count.get() == 200, "Expected all 200 transfers");
        require(a.balance == 1000 && b.balance == 1000, "Incorrect final balances");
        System.out.println("Deadlocked threads: 0");
        System.out.println("Completed transfers: " + count.get());
        System.out.printf("A: $%d | B: $%d | Total: $%d%n",a.balance,b.balance,a.balance+b.balance);
        require(!fixed(a,b,2000), "Insufficient funds should fail");
        require(a.balance == 1000 && b.balance == 1000, "Decline changed balance");
        require(fixed(a,b,1), "One-way transfer failed");
        require(a.balance == 999 && b.balance == 1001, "Wrong direction");
        require(fixed(b,a,1), "Reverse transfer failed");
        require(a.balance == 1000 && b.balance == 1000, "Reverse balance wrong");
        System.out.println("Insufficient funds and direction checks: PASS");
    }
}
