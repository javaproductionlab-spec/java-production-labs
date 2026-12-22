package lab;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {"spring.datasource.hikari.maximum-pool-size=1",
        "spring.datasource.hikari.minimum-idle=1"})
class PoolLabTest {
    static HttpServer stub;
    static volatile CountDownLatch arrived, release;
    static volatile int paymentCode;
    @Autowired PoolLab app;
    @Autowired JdbcTemplate db;

    @DynamicPropertySource
    static void payment(DynamicPropertyRegistry properties) throws Exception {
        stub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        stub.createContext("/pay", exchange -> {
            arrived.countDown();
            try {
                release.await(5, TimeUnit.SECONDS);
                exchange.sendResponseHeaders(paymentCode, -1);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } finally { exchange.close(); }
        });
        stub.start();
        properties.add("payment.url", () -> "http://127.0.0.1:" + stub.getAddress().getPort() + "/pay");
    }
    @AfterAll static void stop() { stub.stop(0); }
    @BeforeEach void reset() {
        db.update("DELETE FROM lab_orders");
        paymentCode = 200;
        arrived = new CountDownLatch(1);
        release = new CountDownLatch(1);
    }

    @Test void brokenBlocksNextOrder() throws Exception { checkMode("broken", 1); }
    @Test void fixedLeavesConnectionAvailable() throws Exception { checkMode("fixed", 0); }

    void checkMode(String mode, int expectedActive) throws Exception {
        var first = CompletableFuture.supplyAsync(() -> app.order(mode));
        try {
            assertTrue(arrived.await(4, TimeUnit.SECONDS));
            assertEquals(expectedActive, app.snapshot().get("active"));
            if (expectedActive == 1)
                assertEquals(503, app.order(mode).getStatusCode().value());
            else
                assertEquals("PENDING", db.queryForObject("SELECT payment_status FROM lab_orders", String.class));
        } finally { release.countDown(); }
        assertEquals(200, first.get(4, TimeUnit.SECONDS).getStatusCode().value());
        assertEquals("PAID", db.queryForObject("SELECT payment_status FROM lab_orders", String.class));
    }
    @Test void uncertainPaymentIsNeverMarkedPaid() {
        paymentCode = 500;
        release.countDown();
        assertEquals(502, app.order("fixed").getStatusCode().value());
        assertEquals("UNKNOWN", db.queryForObject("SELECT payment_status FROM lab_orders", String.class));
    }
}
