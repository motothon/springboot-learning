package com.motothon.learning.service;

import java.util.ArrayList;
import java.util.List;

import com.motothon.learning.dto.PracticeLogRequest;
import com.motothon.learning.dto.PracticeLogResponse;
import org.springframework.stereotype.Service;

@Service
public class PracticeLogService {

    private final List<PracticeLogResponse> logs = new ArrayList<>();

    public synchronized PracticeLogResponse create(PracticeLogRequest request) {
        PracticeLogResponse saved = new PracticeLogResponse(
                logs.size() + 1L, request.title(), request.minutes(), request.published());
        logs.add(saved);
        return saved;
    }
}
