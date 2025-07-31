package com.example.POC.dto;

public class LoadTestResult {
    private int concurrency;
    private int totalRequests;
    private int successCount;
    private int failureCount;
    private double durationSeconds;
    private double throughputRps;
    private double minMs;
    private double maxMs;
    private double avgMs;
    private double p50Ms;
    private double p95Ms;
    private double p99Ms;
    private boolean usedVirtualThreads;
    private long idRangeUpper;

    public int getConcurrency() { return concurrency; }
    public void setConcurrency(int concurrency) { this.concurrency = concurrency; }
    public int getTotalRequests() { return totalRequests; }
    public void setTotalRequests(int totalRequests) { this.totalRequests = totalRequests; }
    public int getSuccessCount() { return successCount; }
    public void setSuccessCount(int successCount) { this.successCount = successCount; }
    public int getFailureCount() { return failureCount; }
    public void setFailureCount(int failureCount) { this.failureCount = failureCount; }
    public double getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(double durationSeconds) { this.durationSeconds = durationSeconds; }
    public double getThroughputRps() { return throughputRps; }
    public void setThroughputRps(double throughputRps) { this.throughputRps = throughputRps; }
    public double getMinMs() { return minMs; }
    public void setMinMs(double minMs) { this.minMs = minMs; }
    public double getMaxMs() { return maxMs; }
    public void setMaxMs(double maxMs) { this.maxMs = maxMs; }
    public double getAvgMs() { return avgMs; }
    public void setAvgMs(double avgMs) { this.avgMs = avgMs; }
    public double getP50Ms() { return p50Ms; }
    public void setP50Ms(double p50Ms) { this.p50Ms = p50Ms; }
    public double getP95Ms() { return p95Ms; }
    public void setP95Ms(double p95Ms) { this.p95Ms = p95Ms; }
    public double getP99Ms() { return p99Ms; }
    public void setP99Ms(double p99Ms) { this.p99Ms = p99Ms; }
    public boolean isUsedVirtualThreads() { return usedVirtualThreads; }
    public void setUsedVirtualThreads(boolean usedVirtualThreads) { this.usedVirtualThreads = usedVirtualThreads; }
    public long getIdRangeUpper() { return idRangeUpper; }
    public void setIdRangeUpper(long idRangeUpper) { this.idRangeUpper = idRangeUpper; }
}
