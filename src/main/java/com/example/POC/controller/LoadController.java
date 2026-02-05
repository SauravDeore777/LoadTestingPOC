package com.example.POC.controller;

import com.example.POC.dto.LoadTestResult;
import com.example.POC.service.LoadTestService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/load")
public class LoadController {

    private final LoadTestService svc;

    public LoadController(LoadTestService svc) {
        this.svc = svc;
    }

    // Existing read test
    @GetMapping("/read")
    public LoadTestResult read(@RequestParam(defaultValue = "500") int concurrency,
                               @RequestParam(defaultValue = "500") int totalRequests,
                               @RequestParam(defaultValue = "true") boolean uniqueIds,
                               @RequestParam(defaultValue = "10000") long idRangeUpper,
                               @RequestParam(defaultValue = "false") boolean useVirtual) throws InterruptedException {
        return svc.runReadTest(concurrency, uniqueIds, totalRequests, idRangeUpper, useVirtual);
    }

    // NEW: insert test
    @GetMapping("/insert")
    public LoadTestResult insert(@RequestParam(defaultValue="500") int concurrency,
                                 @RequestParam(defaultValue="500") int totalRequests,
                                 @RequestParam(defaultValue="false") boolean useVirtual) throws InterruptedException {
        return svc.runInsertTest(concurrency, totalRequests, useVirtual);
    }

    // NEW: update test
    @GetMapping("/update")
    public LoadTestResult update(@RequestParam(defaultValue="500") int concurrency,
                                 @RequestParam(defaultValue="500") int totalRequests,
                                 @RequestParam(defaultValue="10000") long idRangeUpper,
                                 @RequestParam(defaultValue="false") boolean useVirtual) throws InterruptedException {
        return svc.runUpdateTest(concurrency, totalRequests, useVirtual, idRangeUpper);
    }

    // NEW: 500 concurrent reads + 500 concurrent inserts (or any mix)
    @GetMapping("/mixed")
    public Map<String, LoadTestResult> mixed(@RequestParam(defaultValue="500") int readConcurrency,
                                             @RequestParam(defaultValue="500") int writeConcurrency,
                                             @RequestParam(defaultValue="500") int readTotal,
                                             @RequestParam(defaultValue="500") int writeTotal,
                                             @RequestParam(defaultValue="10000") long idRangeUpper,
                                             @RequestParam(defaultValue="false") boolean useVirtual) throws InterruptedException {
        LoadTestResult res = svc.runMixedTest(readConcurrency, writeConcurrency, readTotal, writeTotal, useVirtual, idRangeUpper);
        return Map.of("mixed", res);
    }
}
