# Incident 01  /  Checkout failures

**Goal** · Explain why the database pool runs out while the payment service is slow. Keep the pool size constant.

## Investigation

1. Start the lite stack using the manual instructions in README.md. Before sending traffic, open http://127.0.0.1:8080/pool and record active, idle and waiting.
2. Run the broken burst. Read the “During payment” snapshot taken about 300 ms into the burst. Record the two custom counters. Why might the pool already look healthy when you refresh the browser?
3. Inspect http://127.0.0.1:8080/actuator/metrics/hikaricp.connections.timeout after each burst. The count is cumulative within this process. Compare changes, not just totals.
4. Predict what will change if you move payment outside the transaction. Run fixed and record the same values. Did payment itself get faster?
5. Optional experiment — change fixedDelayMilliseconds in mappings/payment.json to 50, restart the payment container, then run broken again. Its rejection threshold may intentionally fail. Restore 2000 and restart payment afterwards.

| Run | Active | Idle | Waiting | Paid | Rejected |
|---|---|---|---|---|---|
| Broken | | | | | |
| Fixed | | | | | |

**Hint 1** · The first insert borrows a connection. Which line releases it?

**Hint 2** · Compare the payment delay to the maximum time a caller can wait to borrow a connection.

## Answer key

In broken mode three transactions insert a row each, then wait for HTTP while retaining all three connections. The other nine callers have just 600 ms to borrow a connection. Payment takes about two seconds. A waiting caller can time out before the first transaction commits. This is temporary saturation. No permanent connection leak is required.

In fixed mode the insert commits first. The service holds no JDBC connection during payment. A second short transaction records the result. Payment remains slow. The pool is available to other work during that wait.

| Local H2 measurement | Active | Idle | Waiting | Paid | Rejected |
|---|---:|---:|---:|---:|---:|
| Broken | 3 | 0 | 9 | 3 | 9 |
| Fixed | 0 | 3 | 0 | 12 | 0 |

Each run includes a separate warmup request excluded from the two custom counters. Generic HTTP statistics also include health, warmup and observation. The snapshot is a sample. Results vary by machine. A fast rejection can lower average latency, so check successful orders first.

## What the fix costs

Two commits leave a window where a payment may succeed while the order remains PENDING. The demo marks uncertain HTTP outcomes UNKNOWN when possible. A crash or final database outage can still leave PENDING. The mock accepts a request header but does not enforce deduplication. Each new POST creates a new ID. Never retry real charges blindly.

For a real system, persist a stable client operation key, enforce uniqueness, use provider-supported idempotency, reconcile stale orders against the provider and limit outbound concurrency. Test recovery separately. The experiment isolates connection occupancy and does not implement a production payment system.

## Write your incident report

- Customer impact and affected request count
- Evidence that distinguishes connection waiting from payment errors
- Root cause and alternative explanations ruled out
- Change made and result under identical traffic
- Remaining risk and one recovery test
