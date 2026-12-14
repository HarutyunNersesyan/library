package am.demo.library.borrows;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Component
public class BorrowEventProducer {
    private static final Logger log = LoggerFactory.getLogger(BorrowEventProducer.class);
    private final JdbcTemplate jdbc;
    private final KafkaTemplate<String, String> kafka;

    public BorrowEventProducer(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka) {
        this.jdbc = jdbc;
        this.kafka = kafka;
    }

    @Scheduled(fixedDelayString = "${library.outbox.delay-ms:1000}")
    @Transactional
    public void publish() {
        var rows = jdbc.query("""
                SELECT event_id, book_id, payload FROM borrow_outbox
                WHERE published_at IS NULL ORDER BY created_at, event_id
                LIMIT 1 FOR UPDATE SKIP LOCKED
                """, (rs, i) -> new PendingEvent(rs.getObject("event_id", UUID.class),
                rs.getLong("book_id"), rs.getString("payload")));
        for (PendingEvent event : rows) {
            try {
                kafka.send(KafkaTopicConfig.TOPIC, Long.toString(event.bookId()), event.payload())
                        .get(20, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Kafka publishing interrupted", e);
            } catch (Exception e) {
                throw new IllegalStateException("Kafka unavailable; outbox will retry", e);
            }
            jdbc.update("UPDATE borrow_outbox SET published_at = now() WHERE event_id = ?", event.id());
            log.info("Published book-borrowed event {} for book {}", event.id(), event.bookId());
        }
    }

    private record PendingEvent(UUID id, long bookId, String payload) {}
}
