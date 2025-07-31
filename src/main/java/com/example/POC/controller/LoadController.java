package com.example.POC.controller;

import com.example.POC.dto.LoadTestResult;
import com.example.POC.service.LoadTestService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/load")
public class LoadController {

    private final LoadTestService load;

    public LoadController(LoadTestService load) {
        this.load = load;
    }

    /**
     * Run read load-test.
     *
     * Examples:
     *  - /load/read                      -> 500 concurrent, 500 requests, unique IDs, idRange=10000, virtual threads on
     *  - /load/read?concurrency=300      -> 300 tasks
     *  - /load/read?totalRequests=2000   -> 500 conc, 2000 total ops
     *  - /load/read?useVirtual=false     -> use platform threads
     */
    @GetMapping("/read")
    public LoadTestResult read(@RequestParam(defaultValue = "500") int concurrency,
                               @RequestParam(defaultValue = "true") boolean uniqueIds,
                               @RequestParam(defaultValue = "0") int totalRequests,
                               @RequestParam(defaultValue = "10000") long idRangeUpper,
                               @RequestParam(defaultValue = "true") boolean useVirtual) throws InterruptedException {

        if (totalRequests <= 0) totalRequests = concurrency;
        return load.runReadTest(concurrency, uniqueIds, totalRequests, idRangeUpper, useVirtual);
    }



}
