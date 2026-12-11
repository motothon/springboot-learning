package com.motothon.learning.service;

import com.motothon.learning.dto.PracticeLogRequest;
import com.motothon.learning.dto.PracticeLogResponse;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PracticeLogServiceTest {

    @Test
    void idsStartAtOneAndIncreaseByOne() {
        PracticeLogService logs = new PracticeLogService();
        PracticeLogResponse first = logs.create(new PracticeLogRequest("最初", 1, false));
        PracticeLogResponse second = logs.create(new PracticeLogRequest("次", 2, true));
        assertEquals(1L, first.id());
        assertEquals(2L, second.id());
    }
}
