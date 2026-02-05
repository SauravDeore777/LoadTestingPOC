package com.example.POC.controller;

import com.example.POC.dto.LoadTestResult;
import com.example.POC.service.LoadTestService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.eq;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = LoadController.class)
class LoadControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private LoadTestService loadTestService;

    private LoadTestResult sampleResult(int concurrency, int totalRequests, boolean useVirtual, long idRangeUpper) {
        LoadTestResult r = new LoadTestResult();
        r.setTestKind("update");
        r.setConcurrency(concurrency);
        r.setTotalRequests(totalRequests);
        r.setSuccessCount(totalRequests);
        r.setFailureCount(0);
        r.setDurationSeconds(1.0);
        r.setThroughputRps(totalRequests);
        r.setMinMs(1);
        r.setMaxMs(10);
        r.setAvgMs(5);
        r.setP50Ms(5);
        r.setP95Ms(9);
        r.setP99Ms(10);
        r.setUsedVirtualThreads(useVirtual);
        r.setIdRangeUpper(idRangeUpper);
        return r;
    }

    @Test
    @DisplayName("GET /load/update uses default parameters and delegates to service")
    void update_usesDefaultParams() throws Exception {
        int defaultConcurrency = 500;
        int defaultTotal = 500;
        long defaultIdRangeUpper = 10_000L;
        boolean defaultUseVirtual = false;

        Mockito.when(loadTestService.runUpdateTest(
                        eq(defaultConcurrency),
                        eq(defaultTotal),
                        eq(defaultUseVirtual),
                        eq(defaultIdRangeUpper)))
                .thenReturn(sampleResult(defaultConcurrency, defaultTotal, defaultUseVirtual, defaultIdRangeUpper));

        mockMvc.perform(get("/load/update"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.testKind").value("update"))
                .andExpect(jsonPath("$.concurrency").value(defaultConcurrency))
                .andExpect(jsonPath("$.totalRequests").value(defaultTotal))
                .andExpect(jsonPath("$.idRangeUpper").value((int) defaultIdRangeUpper));

        Mockito.verify(loadTestService).runUpdateTest(
                eq(defaultConcurrency),
                eq(defaultTotal),
                eq(defaultUseVirtual),
                eq(defaultIdRangeUpper)
        );
    }

    @Test
    @DisplayName("GET /load/update passes explicit query parameters to service")
    void update_usesProvidedParams() throws Exception {
        int concurrency = 100;
        int total = 200;
        long idRangeUpper = 50_000L;
        boolean useVirtual = true;

        Mockito.when(loadTestService.runUpdateTest(
                        eq(concurrency),
                        eq(total),
                        eq(useVirtual),
                        eq(idRangeUpper)))
                .thenReturn(sampleResult(concurrency, total, useVirtual, idRangeUpper));

        mockMvc.perform(get("/load/update")
                        .param("concurrency", String.valueOf(concurrency))
                        .param("totalRequests", String.valueOf(total))
                        .param("idRangeUpper", String.valueOf(idRangeUpper))
                        .param("useVirtual", String.valueOf(useVirtual)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.testKind").value("update"))
                .andExpect(jsonPath("$.concurrency").value(concurrency))
                .andExpect(jsonPath("$.totalRequests").value(total))
                .andExpect(jsonPath("$.idRangeUpper").value((int) idRangeUpper));

        Mockito.verify(loadTestService).runUpdateTest(
                eq(concurrency),
                eq(total),
                eq(useVirtual),
                eq(idRangeUpper)
        );
    }
}


