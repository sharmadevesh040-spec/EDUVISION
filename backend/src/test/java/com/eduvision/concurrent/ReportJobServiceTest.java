package com.eduvision.concurrent;

import com.eduvision.domain.EduClass;
import com.eduvision.repository.EduClassRepository;
import com.eduvision.service.AnalyticsService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReportJobServiceTest {

    @Test
    void completesAReportJobAsynchronously() throws Exception {
        EduClassRepository classes = mock(EduClassRepository.class);
        AnalyticsService analytics = mock(AnalyticsService.class);

        EduClass c = new EduClass();
        c.id = 42L;
        c.name = "Grade 10 Science";

        Map<String, Object> row = Map.of("studentId", 1L, "name", "Asha", "avgCompletionPercent", 80);
        when(classes.findById(42L)).thenReturn(Optional.of(c));
        when(analytics.compute(c)).thenReturn(Map.of("perStudent", List.of(row)));

        ReportJobService service = new ReportJobService(classes, analytics);
        try {
            String jobId = service.submit(42L);
            assertNotNull(jobId);

            Map<String, Object> job = null;
            long deadline = System.currentTimeMillis() + 3000;
            while (System.currentTimeMillis() < deadline) {
                job = service.get(jobId).orElseThrow();
                String status = String.valueOf(job.get("status"));
                if ("DONE".equals(status) || "FAILED".equals(status)) {
                    break;
                }
                Thread.sleep(20);
            }

            assertNotNull(job);
            assertEquals("DONE", job.get("status"));
            assertEquals(42L, job.get("classId"));
            assertEquals(1, job.get("rowCount"));
            assertEquals(1, service.list().size());
            assertTrue(service.size() >= 1);
        } finally {
            service.shutdown();
        }
    }
}
