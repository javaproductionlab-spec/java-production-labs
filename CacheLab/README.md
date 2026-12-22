# Java Production Lab • Why did the cache keep 5,000 results?

A request ends. Its result stays in memory. Who is holding it? Follow one result through this small Java experiment, then play the three-key quiz.

## Start here

1. Install a full JDK 21 if needed. No Maven, Docker, database or extra libraries are required.
2. Extract the ZIP. Open the folder containing CacheLab.java and LruQuiz.java. On Windows, click the address bar in File Explorer, type powershell and press Enter. On macOS or Linux, open a terminal in the same folder.
3. Run these commands one at a time.

```sh
java -version
java -Xmx64m CacheLab.java
java LruQuiz.java
```

The first command should report Java 21. The second runs both tests with a 64 MiB maximum Java heap. The third shows the quiz. Java compiles each source file in memory. Compare your results with the two output files here.

## Follow the full video

### 00:19 • What stays in memory?

```java
cache.put(id, new byte[BYTES]);
```

Imagine a shop looking up product 42. The number 42 is the key. The array represents its saved result. Each array holds 1,024 bytes, or 1 KiB. While the map is reachable, it keeps the stored arrays reachable too. Finishing a request does not remove its entry. The loop simulates requests with unique IDs, without a web server.

### 00:50 • Reproduce the problem

Open CacheLab.java. In main, run(false) turns removal off. The loop inserts keys 0 through 4,999 and prints one line per 1,000 inserts. Look at the last line starting with unbounded. The cache still holds 5,000 entries.

### 01:28 • Read the fix

The constructor uses (128, 0.75f, true). 128 sets the starting capacity. 0.75 is the load factor used when resizing. The final true orders entries by use. A successful get moves that key to the most recently used end.

```java
return bounded && size() > LIMIT;
```

After a new insert, LinkedHashMap calls removeEldestEntry. In run(true), the size can briefly reach 101. The rule returns true, so Java removes the least recently used entry. At exactly 100 the rule returns false. Using >= would remove one too soon.

### 02:13 • Check the result

| Unique inserts | Without removal | With removal |
| ---: | ---: | ---: |
| 1,000 | 1,000 | 100 |
| 3,000 | 3,000 | 100 |
| 5,000 | 5,000 | 100 |

The payload fell by (5,000 − 100) / 5,000 = 98%. This counts only saved array contents. It excludes keys, map entries, array headers and other heap objects. Removal makes an array eligible for collection if nothing else holds it. Collection may happen later.

After printing, the program also reads 4900 and adds 5000. The read protects 4900, so 4901 leaves. A failed check throws AssertionError. Success adds no extra line.

### 02:34 • What does this prove?

The cap works for this single-thread example. Each key is unique in the measured loop, so the test cannot show whether caching improves response times. For a real service, measure repeated lookups, hit rate and latency. Consider item sizes, expiry and concurrent access. This map is unsafe for concurrent use without coordination.

## Play the Short

Read each row from least recently used to most recently used.

| Operation | Keys | Why |
| --- | --- | --- |
| Add A, B, C | A B C | Three places are full. |
| cache.get("A") | B C A | A was just used. |
| cache.put("D", 4) | B C A D | The removal hook sees four entries. |
| return size() > 3 | C A D | B leaves first. |

Try a change in a copy of LruQuiz.java. Comment out cache.get("A") and change the expected list and error text to B, C, D. Run again. A leaves because it was never read. Restore the original for the video result.

## If a command fails

- Java is not recognized: install JDK 21, make sure its bin folder is on PATH, and reopen the terminal.
- File not found: run dir on Windows or ls on macOS/Linux. Both .java files should be visible. Extract the ZIP first.
- Compiler missing: use a full JDK. Check javac -version in the same terminal.
- AssertionError after editing: compare the final keys with the expected list. Start again from the ZIP if necessary.
