# Java Production Lab — Two transfers that never finish

A pure Java 21 lab for understanding and diagnosing monitor deadlock.

## Prerequisites

Install a JDK 21 distribution and verify with `java -version`. No Maven, Spring, network access, or database is required. The commands below work in Windows PowerShell, macOS Terminal and Linux.

From the extracted project directory:

```
java TransferLab.java broken
java TransferLab.java fixed
```

Expected broken output: two deadlocked threads with reciprocal lock owners, zero completed transfers. Source line numbers and owner order may vary. The gate is only a test mechanism to force both workers to hold the first lock. Both workers are daemon threads so the JVM can exit after the diagnostic has been printed.

Expected fixed output: zero deadlocked threads, 200 completed transfers, A and B each $1000 (total $2000), and passing insufficient-funds and transfer-direction checks. Assertion failure exits nonzero. Repeat the fixed mode to check stability. The identical workload is 100 one-dollar transfers each way; only broken mode injects the lab-only gate.

## Diagnosis and fix

Use the Java management API to find the deadlocked threads. In a real service with an appropriate JDK and permission, inspect a thread dump (e.g. `jcmd <pid> Thread.print`) and confirm the reciprocal owners. A slow blocked operation alone does not prove deadlock.
Assign distinct accounts globally unique immutable IDs and share the same objects within one JVM. Acquire their monitors in ascending ID order, and keep the actual from/to direction when modifying the balances. All accesses to associated mutable state must use the same protection policy. Never hold these locks over unnecessary I/O. Monitor locks are local to one JVM; production financial transfers require durable database transactions and coordination across services, with validation and failure recovery. This is an educational whole-dollar model, not a banking implementation or benchmark.

See broken.txt and fixed.txt for actual output.
