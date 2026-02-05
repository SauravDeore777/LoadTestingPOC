package com.example.POC.dto;

import lombok.Data;

@Data
public class LoadTestResult {
    private String  testKind;          // NEW: "read", "insert", or "mixed"
    private int     concurrency;
    private int     totalRequests;
    private int     successCount;
    private int     failureCount;
    private double  durationSeconds;
    private double  throughputRps;
    private double  minMs;
    private double  maxMs;
    private double  avgMs;
    private double  p50Ms;
    private double  p95Ms;
    private double  p99Ms;
    private boolean usedVirtualThreads;
    private long    idRangeUpper;
}
