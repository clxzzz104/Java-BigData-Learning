package com.charging.analysis.service;

import com.charging.analysis.model.AuditLogEntry;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class AuditLogService {

    private static final int MAX_ENTRIES = 1000;

    private final AtomicLong idGenerator = new AtomicLong(0);
    private final ConcurrentLinkedDeque<AuditLogEntry> logs = new ConcurrentLinkedDeque<>();

    public void record(String username, String role, String action, String resource, String status, String details) {
        AuditLogEntry entry = AuditLogEntry.builder()
            .id(idGenerator.incrementAndGet())
            .timestamp(System.currentTimeMillis())
            .username(username)
            .role(role)
            .action(action)
            .resource(resource)
            .status(status)
            .details(details)
            .build();

        logs.addFirst(entry);
        while (logs.size() > MAX_ENTRIES) {
            logs.pollLast();
        }
    }

    public List<AuditLogEntry> listAll() {
        List<AuditLogEntry> result = new ArrayList<>(logs);
        result.sort(Comparator.comparingLong(AuditLogEntry::getTimestamp).reversed());
        return result;
    }

    public int count() {
        return logs.size();
    }
}
