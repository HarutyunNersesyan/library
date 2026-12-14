package am.demo.library.borrows;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class BorrowEventOutbox {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public BorrowEventOutbox(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(Borrowing borrowing) {
        var event = new BorrowCreatedEvent(UUID.randomUUID(), borrowing.getId(),
                borrowing.getBookId(), borrowing.getBorrowedAt());
        try {
            jdbc.update("INSERT INTO borrow_outbox(event_id, book_id, payload) VALUES (?, ?, ?)",
                    event.eventId(), event.bookId(), mapper.writeValueAsString(event));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize borrowing event", e);
        }
    }
}
