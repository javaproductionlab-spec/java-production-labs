# Java Production Lab  /  01
## When payment latency exhausts the connection pool

A fictional checkout service goes from healthy to rejecting orders in seconds. You have three database connections. Can you restore throughput without increasing the pool?

**First run** · Allow time to download images and Maven dependencies. Use a personal machine, synthetic data and a local Docker engine with Linux containers and Compose v2. Port 8080 must be free. No cloud account, real payment processor or API key is involved.

### Windows quick start

Extract the entire ZIP. Open PowerShell in the folder containing pom.xml. Start Docker Desktop and run

    .\demo.ps1

This builds and tests the app, starts H2 in memory and WireMock, waits for health, then runs two k6 bursts. Read orders_paid and db_rejections in each summary. An expected 503 in broken mode is part of the exercise. The script leaves the app running for inspection. Remove it with

    docker compose -f lite.yaml down

If scripts are restricted, use these individual commands in PowerShell or a terminal instead. Wait for the health URL to show UP before running k6.

    docker compose -f lite.yaml up -d --build app
    curl.exe http://127.0.0.1:8080/actuator/health
    docker compose -f lite.yaml run --rm load run -e MODE=broken /scripts/burst.js
    docker compose -f lite.yaml run --rm load run -e MODE=fixed /scripts/burst.js
    docker compose -f lite.yaml down

On Linux or macOS replace curl.exe with curl. Use the same Compose file for every command in a run. The lab uses disposable storage.

### Optional SQL Server track

Stop the lite stack first. Use an x86-64 Docker host with enough memory for SQL Server and the app. The SQL profile sets ACCEPT_EULA=Y for SQL Server Developer. Review Microsoft's terms before running it. Use only for development and testing. The database is private to Compose. The demo uses sa and trusts the disposable server certificate for convenience. Do not reuse these settings in a deployed service.

In the same PowerShell window run

    $env:LAB_PASSWORD = "Lab!" + [guid]::NewGuid().ToString("N") + "9aZ"
    .\demo.ps1 -SqlServer
    docker compose -f compose.yaml down -v
    Remove-Item Env:LAB_PASSWORD

The init service creates PoolLab, then Spring creates dbo.lab_orders. An init container exiting with code 0 is expected. The cleanup command removes the lab's database storage. For manual execution use the four lite commands above with compose.yaml and set the password first.

### Without Docker

Use JDK 21 and Maven 3.9 to run **mvn clean package**. Three tests use H2 and an embedded HTTP stub. No other software is required for these tests. Open pom.xml in IntelliJ and select JDK 21 to explore the code.

To reproduce the recorded HTTP comparison, place WireMock standalone 3.13.1 in the project root as wire.jar and install k6 1.0.0. In separate terminals from this folder start

    java -jar wire.jar --bind-address 127.0.0.1 --port 9090 --async-response-enabled true --async-response-threads 24
    java -jar target/pool-lab-1.0.jar --server.address=127.0.0.1

Then run these sequentially after health is UP. Stop both Java processes with Ctrl+C afterwards.

    k6 run -e BASE=http://127.0.0.1:8080 -e MODE=broken load/burst.js
    k6 run -e BASE=http://127.0.0.1:8080 -e MODE=fixed load/burst.js

### Where to look

- WORKBOOK.md contains the incident, hints, solution and a short incident report template.
- evidence/ contains actual local H2 runs with Java 21, WireMock and k6 plus the Maven test summary. Both Compose configurations passed docker compose config validation. Docker containers, SQL Server and the PowerShell launcher have not been executed here.
- src/main/java/lab/PoolLab.java contains both endpoints and the connection snapshot.
- src/main/resources holds the pool settings and both SQL scripts. mappings/payment.json sets latency. load/burst.js defines the experiment.

### Troubleshooting

- Health unavailable — check docker compose -f lite.yaml ps -a and docker compose -f lite.yaml logs --tail 60. For SQL use compose.yaml and inspect sql and init first.
- Warmup failed or 502 — check the payment container logs and mounted mappings directory. A payment error is a separate failure from pool acquisition.
- Broken threshold failed — confirm 12 clients, three connections, a 600 ms acquisition timeout and a 2,000 ms payment delay. Avoid simultaneous runs. A very slow host can spread out the burst.
- Unexpected 503 in fixed mode — inspect database readiness and pool waiters. A 503 means transaction startup failed. It alone cannot establish the cause.
