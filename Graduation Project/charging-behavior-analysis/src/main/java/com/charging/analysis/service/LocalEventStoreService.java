package com.charging.analysis.service;

import com.charging.analysis.model.ChargingEvent;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class LocalEventStoreService {

    private static final int MAX_EVENTS = 100000;

    private final Object lock = new Object();
    private final List<ChargingEvent> events = new ArrayList<>();

    public void addEvent(ChargingEvent event) {
        synchronized (lock) {
            events.add(event);
            trimIfNeeded();
        }
    }

    public void addEvents(List<ChargingEvent> batch) {
        synchronized (lock) {
            events.addAll(batch);
            trimIfNeeded();
        }
    }

    public List<ChargingEvent> snapshot() {
        synchronized (lock) {
            return new ArrayList<>(events);
        }
    }

    private void trimIfNeeded() {
        int overflow = events.size() - MAX_EVENTS;
        if (overflow > 0) {
            events.subList(0, overflow).clear();
        }
    }
}
