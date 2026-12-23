# Why a guest sees the previous trace ID

A synthetic Java 21 debugging exercise from Java Production Lab. One named platform worker processes a tagged request and then an untagged guest. Each guest must read null. A stale tag can mislead someone investigating a log. No server, network, credentials, build tool or external libraries are needed.

## Run

Install a full JDK 21 and put its bin directory on PATH. Extract the ZIP or clone the repository. Open the directory containing ThreadLocalLab. If already inside that folder, skip the first command.

Windows PowerShell or Command Prompt

```powershell
cd ThreadLocalLab
java -version
java TraceLab.java BROKEN error
java TraceLab.java HAPPY_ONLY ok
java TraceLab.java HAPPY_ONLY error
java TraceLab.java FIXED error
java TraceLab.java FIXED ok
java TraceLab.java test
```

macOS, Linux or Git Bash

```sh
cd ThreadLocalLab
java -version
java TraceLab.java BROKEN error
java TraceLab.java HAPPY_ONLY ok
java TraceLab.java HAPPY_ONLY error
java TraceLab.java FIXED error
java TraceLab.java FIXED ok
java TraceLab.java test
```

Run one command at a time. The launcher compiles the file in memory. Mode names are case sensitive. Both BROKEN paths and HAPPY_ONLY error deliberately exit nonzero with an AssertionError saying “Guest expected null”. The other demos and the test suite exit zero. The test command alone is suitable for an automated check. It asserts expected behavior for all six scenarios, including the known failures. No -ea flag is needed.

## Expected test output

```text
R17=T17 R18=T17
BROKEN fail=false stale=100/100
R17=error R18=T17
BROKEN fail=true stale=100/100
R17=T17 R18=null
HAPPY_ONLY fail=false stale=0/100
R17=error R18=T17
HAPPY_ONLY fail=true stale=100/100
R17=T17 R18=null
FIXED fail=false stale=0/100
R17=error R18=null
FIXED fail=true stale=0/100
PASS 6 cases
```

Each demo prints the two lines for its own case before any assertion. Only the first pair is named in the output. The counter covers all 100 pairs, with a different tag for each pair.

## Debug it

1. In replay, step over the first submit and wait at first.get(). An injected handler exception is captured by the future. The driver checks its cause before continuing.
2. Break inside handle at TRACE.set and TRACE.get. Inspect the worker, not the driver. A missing ID skips the write. A successful guest can therefore read the previous task’s value even when the tasks never overlap.
3. Compare the success-only remove with the finally block. The throw bypasses the former. The latter runs on both tested exits. A local result survives removal.
4. Use FIXED error to replay the same 100 pairs with cleanup. Verify FIXED ok as well. Try adding a second tagged/guest pair with a different tag and checking both results.

## Limits

This lab owns the outer task boundary and starts each scenario with a fresh executor. Each pair runs serially. These are correctness counts under forced reuse, not production rates, heap measurements or throughput estimates. The example simulates a log tag by returning a value. It never reads real request data. In nested scopes preserve and restore the caller's binding. For a handoff across threads, pass explicit context or use your framework's propagation mechanism. Setting null and removing a binding can differ when an initializer is present.
