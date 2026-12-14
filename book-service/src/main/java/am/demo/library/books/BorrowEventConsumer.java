package am.demo.library.books;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class BorrowEventConsumer {
    private static final Logger log = LoggerFactory.getLogger(BorrowEventConsumer.class);
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public BorrowEventConsumer(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @KafkaListener(topics = KafkaTopicConfig.TOPIC)
    @Transactional
    public void consume(String payload) throws JsonProcessingException {
        BorrowCreatedEvent event = mapper.readValue(payload, BorrowCreatedEvent.class);
        if (event.eventId() == null || event.bookId() == null || event.borrowingId() == null) {
            throw new IllegalArgumentException("Incomplete borrowing event");
        }
        int inserted = jdbc.update("INSERT INTO processed_borrow_events(event_id) VALUES (?) ON CONFLICT DO NOTHING",
                event.eventId());
        if (inserted == 0) {
            log.info("Duplicate event ignored: {}", event.eventId());
            return;
        }
        int updated = jdbc.update("UPDATE books SET checkout_count = checkout_count + 1 WHERE id = ?", event.bookId());
        if (updated == 0) {
            log.warn("Book {} no longer exists; event {} recorded without increment", event.bookId(), event.eventId());
        } else {
            log.info("Processed event {}; incremented checkout_count for book {}", event.eventId(), event.bookId());
        }
    }
}
