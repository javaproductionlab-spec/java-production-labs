# Java Production Lab

Reproduce a failure, follow one request through the code, then run the same test after the fix. All examples use synthetic data.

[Download all labs as a ZIP](https://github.com/javaproductionlab-spec/java-production-labs/archive/refs/heads/main.zip) · [YouTube channel](https://www.youtube.com/@javaproductionlab)

| Start here | What you will see | Requirements |
| --- | --- | --- |
| [01 · HikariCP pool exhaustion](PoolLab/README.md) · [Watch](https://www.youtube.com/watch?v=xzRGsg_6uaE) | Why nine orders timed out while three connections waited for payment | Docker with Compose v2 |
| [02 · Java cache growth](CacheLab/README.md) · [Watch](https://www.youtube.com/watch?v=K3JkhT7qcYw) | Why 5,000 saved results stayed in memory and how to keep only 100 | JDK 21 |
| [Quiz · Which key leaves?](CacheLab/LruQuiz.java) | Read A before adding D. Predict which of A, B and C leaves first. | JDK 21 |

## Run your first experiment

Extract the ZIP. Open a terminal in the folder containing **CacheLab** and **PoolLab**. On Windows, open that folder in File Explorer, type `powershell` in the address bar and press Enter.

```sh
cd CacheLab
java -version
java -Xmx64m CacheLab.java
java LruQuiz.java
```

Compare the two lines showing `requests=5000`. The first keeps 5,000 KiB of array data and the second keeps 100 KiB. The 98% reduction applies only to those arrays. [See the full output](CacheLab/CacheLab-output.txt).

For the quiz, read the printed keys from least to most recently used. Try removing the read of A. [The guide](CacheLab/README.md) explains how to adjust the check for that experiment.

## Investigate a checkout failure

Open [the setup guide](PoolLab/README.md) and start with the local H2 example. Use the [incident workbook](PoolLab/WORKBOOK.md) to record the number of busy connections while payment is in progress. Compare the [first run](PoolLab/evidence/broken.txt) with the [retest](PoolLab/evidence/fixed.txt). Your timings may vary.

These are local teaching examples. Use a personal test environment and keep credentials, customer data and employer logs out of issues and commits.
