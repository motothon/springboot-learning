package com.motothon.learning.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.motothon.learning.dto.AuditLogEntryView;
import org.springframework.stereotype.Component;

@Component
public class AuditLogStore {

    private final List<AuditLogEntryView> entries = new ArrayList<>();

    public synchronized void record(
            String actor,
            String action,
            String result,
            String exceptionClass,
            String recordingMethod) {
        entries.add(new AuditLogEntryView(
                actor, Instant.now(), action, result, exceptionClass, recordingMethod));
    }

    public synchronized List<AuditLogEntryView> listOldestFirst() {
        return List.copyOf(entries);
    }

    public synchronized void clear() {
        entries.clear();
    }

    public synchronized int size() {
        return entries.size();
    }
}
