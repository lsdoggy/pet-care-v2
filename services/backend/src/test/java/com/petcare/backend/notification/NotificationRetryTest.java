package com.petcare.backend.notification;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import com.petcare.backend.user.UserEntity;
import com.petcare.backend.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
class NotificationRetryTest {
    @Autowired NotificationRetryQueue queue;
    @Autowired NotificationRepository rows;
    @Autowired NotificationService service;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean MailSender mail;
    @MockitoBean WebPushTransport transport;

    private UserEntity owner;

    @BeforeEach
    void createOwner() {
        owner = users.save(new UserEntity(UUID.randomUUID() + "@example.test", "unused", null, null));
    }

    private long insert(Instant created, Instant due, String state, String channel) {
        jdbc.update("""
                insert into notifications(user_id,type,title,body,channel_status,created_at,next_attempt_at)
                values(?,?,'Reminder','Body',?,?,?)
                """, owner.getId(), channel, state, created.atOffset(ZoneOffset.UTC), due.atOffset(ZoneOffset.UTC));
        return jdbc.queryForObject("select max(id) from notifications where user_id=?", Long.class, owner.getId());
    }

    @Test
    void deadlineDoesNotMoveWithSentAtAndOnlyDueRowsAreClaimed() {
        Instant now = Instant.parse("2022-01-01T00:00:00Z");
        long old = insert(now.minusSeconds(86400), now, "failed", "email");
        jdbc.update("update notifications set sent_at=? where id=?", now.atOffset(ZoneOffset.UTC), old);
        insert(now.minusSeconds(86401), now, "pending", "push");
        insert(now, now, "read", "email");
        insert(now, now, "sent", "email");
        insert(now, now.plusSeconds(1), "pending", "push");
        long last = insert(now.minusSeconds(86399), now, "pending", "push");
        var batch = queue.claim(now);
        assertNull(rows.findById(old).orElseThrow().getNextAttemptAt());
        assertEquals(1, batch.size());
        assertEquals(last, batch.getFirst().getId());
        assertTrue(queue.finish(batch.getFirst(), now));
        assertNull(rows.findById(last).orElseThrow().getNextAttemptAt());
    }

    @Test
    void orderedBatchesRecoverLeasesAndRejectStaleWorkers() {
        Instant now = Instant.parse("2023-01-01T00:00:00Z");
        for (int i = 0; i < 101; i++) insert(now, now, "failed", "push");
        var first = queue.claim(now);
        assertEquals(100, first.size());
        var second = queue.claim(now);
        assertEquals(1, second.size());
        assertTrue(first.getLast().getId() < second.getFirst().getId());
        assertTrue(queue.claim(now.plusSeconds(299)).isEmpty());
        var recovered = queue.claim(now.plusSeconds(300));
        assertEquals(first.getFirst().getId(), recovered.getFirst().getId());
        assertFalse(queue.finish(first.getFirst(), now.plusSeconds(301)));
        assertTrue(queue.finish(recovered.getFirst(), now.plusSeconds(301)));
    }

    @RepeatedTest(3)
    void concurrentClaimsAreDisjoint(RepetitionInfo run) throws Exception {
        Instant now = Instant.parse("2025-01-01T00:00:00Z").plusSeconds(run.getCurrentRepetition() * 172800L);
        var expected = new java.util.HashSet<Long>();
        for (int i = 0; i < 101; i++) expected.add(insert(now, now, "pending", "push"));
        var start = new java.util.concurrent.CyclicBarrier(2);
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            java.util.concurrent.Callable<java.util.List<Long>> claim = () -> {
                start.await(10, java.util.concurrent.TimeUnit.SECONDS);
                return queue.claim(now).stream().map(NotificationEntity::getId).toList();
            };
            var first = pool.submit(claim);
            var second = pool.submit(claim);
            var ids = new java.util.HashSet<Long>();
            for (var batch : java.util.List.of(first.get(), second.get())) {
                assertTrue(batch.size() <= 100);
                for (long id : batch) assertTrue(ids.add(id), "Duplicate claim " + id);
            }
            // SKIP LOCKED may skip a candidate while the other transaction holds its locks.
            // After both commits any remainder must be available immediately, without advancing time.
            assertTrue(ids.size() >= 100);
            for (var row : queue.claim(now)) assertTrue(ids.add(row.getId()));
            assertEquals(expected, ids);
            assertTrue(queue.claim(now).isEmpty());
        }
    }

    @Test
    void backoffDoublesUntilOneHour() {
        Instant now = Instant.parse("2024-01-01T00:00:00Z");
        long id = insert(now, now.plusSeconds(60), "pending", "push");
        for (int delay : new int[]{1, 2, 4, 8, 16, 32, 60, 60}) {
            now = now.plusSeconds(delay * 60L);
            assertTrue(queue.claim(now.minusSeconds(1)).isEmpty());
            var row = queue.claim(now).getFirst();
            assertEquals(id, row.getId());
            assertTrue(queue.finish(row, now));
        }
    }

    @Test
    void expiredLeaseDoesNotRescheduleUnprocessedRows() {
        var expired = new NotificationEntity(owner.getId(), NotificationType.EMAIL, "Reminder", "Body", null);
        expired.onCreate();
        expired.setNextAttemptAt(Instant.now().minusSeconds(1));
        var leases = mock(NotificationRetryQueue.class);
        when(leases.claim(any())).thenReturn(java.util.List.of(expired));
        var worker = new NotificationService(rows, mock(com.petcare.backend.device.UserDeviceRepository.class),
                users, java.util.List.of(), mail, mock(WebPushSubscriptions.class), leases);
        assertEquals(0, worker.retryPendingAndFailed());
        verifyNoInteractions(mail);
        verify(leases, never()).finish(any(), any());
    }

    @Test
    void failuresAndMissingDevicesWaitAndSuccessStopsRetries() {
        Instant now = Instant.now().minusSeconds(1);
        long email = insert(now, now, "failed", "email");
        long push = insert(now, now, "pending", "push");
        when(mail.send(owner.getEmail(), "Reminder", "Body")).thenReturn(false, true);
        assertEquals(0, service.retryPendingAndFailed());
        for (long id : new long[]{email, push}) {
            var row = rows.findById(id).orElseThrow();
            assertEquals(1, row.getRetryCount());
            assertTrue(row.getNextAttemptAt().isAfter(now.plusSeconds(119)));
        }
        assertEquals(0, service.retryPendingAndFailed());
        verify(mail).send(owner.getEmail(), "Reminder", "Body");
        jdbc.update("update notifications set next_attempt_at=? where id=?", now.atOffset(ZoneOffset.UTC), email);
        assertEquals(1, service.retryPendingAndFailed());
        var sent = rows.findById(email).orElseThrow();
        assertEquals(ChannelStatus.SENT, sent.getChannelStatus());
        assertNull(sent.getNextAttemptAt());
    }
}
