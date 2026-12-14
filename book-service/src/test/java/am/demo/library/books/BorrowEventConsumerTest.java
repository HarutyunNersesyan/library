package am.demo.library.books;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.Instant;
import java.util.UUID;
import static org.mockito.Mockito.*;

class BorrowEventConsumerTest {
    @Test
    void incrementsOnceEvenWhenKafkaRedelivers() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
        var consumer = new BorrowEventConsumer(jdbc, mapper);
        var event = new BorrowCreatedEvent(UUID.randomUUID(), 7L, 3L, Instant.now());
        String payload = mapper.writeValueAsString(event);
        String insert = "INSERT INTO processed_borrow_events(event_id) VALUES (?) ON CONFLICT DO NOTHING";
        String update = "UPDATE books SET checkout_count = checkout_count + 1 WHERE id = ?";
        when(jdbc.update(insert, event.eventId())).thenReturn(1, 0);
        when(jdbc.update(update, event.bookId())).thenReturn(1);
        consumer.consume(payload);
        consumer.consume(payload);
        verify(jdbc, times(2)).update(insert, event.eventId());
        verify(jdbc, times(1)).update(update, event.bookId());
    }
}
