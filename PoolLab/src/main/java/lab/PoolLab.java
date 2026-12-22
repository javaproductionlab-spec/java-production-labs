package lab;

import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;

@SpringBootApplication
@RestController
public class PoolLab {
    public static void main(String[] args) { SpringApplication.run(PoolLab.class, args); }

    private final TransactionTemplate tx;
    private final JdbcTemplate db;
    private final HikariDataSource pool;
    private final URI payment;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2)).build();

    public PoolLab(TransactionTemplate tx, JdbcTemplate db, HikariDataSource pool,
                   @Value("${payment.url}") URI payment) {
        this.tx = tx;
        this.db = db;
        this.pool = pool;
        this.payment = payment;
    }

    @GetMapping("/pool")
    public Map<String,Integer> snapshot() {
        var metrics = pool.getHikariPoolMXBean();
        return Map.of("active", metrics.getActiveConnections(),
                "idle", metrics.getIdleConnections(), "waiting", metrics.getThreadsAwaitingConnection(),
                "max", pool.getMaximumPoolSize());
    }

    @PostMapping("/orders/{mode}")
    public ResponseEntity<?> order(@PathVariable("mode") String mode) {
        String id = UUID.randomUUID().toString();
        try {
            String status;
            if ("broken".equals(mode)) {
                status = tx.execute(t -> {
                    insert(id);
                    return finish(id, charge(id)); // intentionally holds the connection
                });
            } else if ("fixed".equals(mode)) {
                tx.executeWithoutResult(t -> insert(id));
                String result = charge(id); // no database connection held
                status = tx.execute(t -> finish(id, result));
            } else {
                return ResponseEntity.badRequest().body(Map.of("error", "Use broken or fixed"));
            }
            return ResponseEntity.status("PAID".equals(status) ? 200 : 502)
                    .body(Map.of("id", id, "status", status));
        } catch (CannotCreateTransactionException e) {
            return ResponseEntity.status(503).body(Map.of("id", id, "error", "DB_TRANSACTION_UNAVAILABLE"));
        }
    }

    private void insert(String id) {
        db.update("INSERT INTO lab_orders(order_id,payment_status) VALUES (?, 'PENDING')", id);
    }

    private String finish(String id, String status) {
        if (db.update("UPDATE lab_orders SET payment_status=? WHERE order_id=?", status, id) != 1)
            throw new IllegalStateException("Order missing");
        return status;
    }

    private String charge(String id) {
        var request = HttpRequest.newBuilder(payment).timeout(Duration.ofSeconds(8))
                .header("Idempotency-Key", id).POST(HttpRequest.BodyPublishers.noBody()).build();
        try {
            return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() == 200
                    ? "PAID" : "UNKNOWN";
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return "UNKNOWN";
        } catch (IOException ex) {
            return "UNKNOWN";
        }
    }
}
