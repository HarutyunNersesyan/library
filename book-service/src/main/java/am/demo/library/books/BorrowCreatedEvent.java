package am.demo.library.books;

import java.time.Instant;
import java.util.UUID;

public record BorrowCreatedEvent(UUID eventId, Long borrowingId, Long bookId, Instant borrowedAt) {}
