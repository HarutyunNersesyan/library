package am.demo.library.borrows;

import java.time.Instant;
import java.util.UUID;

public record BorrowCreatedEvent(UUID eventId, Long borrowingId, Long bookId, Instant borrowedAt) {}
