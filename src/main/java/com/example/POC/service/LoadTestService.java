package com.example.POC.service;


import com.example.POC.dto.LoadTestResult;
import com.example.POC.repo.ReportRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.Arrays;
import java.util.LongSummaryStatistics;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class LoadTestService {

    private final ReportRepository repo;

    public LoadTestService(ReportRepository repo) {
        this.repo = repo;
    }

    /**
     * Run a read-only load test.
     * @param concurrency number of concurrent tasks (e.g., 500)
     * @param uniqueIds   whether to force unique report IDs across tasks when totalRequests == concurrency
     * @param totalRequests total read operations (default = concurrency)
     * @param idRangeUpper upper bound of report_id (inclusive), default = 10000
     * @param useVirtualThreads true to use Java virtual threads (JDK 21+)
     */
    @Transactional(readOnly = true)
    public LoadTestResult runReadTest(int concurrency,
                                      boolean uniqueIds,
                                      int totalRequests,
                                      long idRangeUpper,
                                      boolean useVirtualThreads) throws InterruptedException {

        totalRequests = Math.max(totalRequests, concurrency);
        long[] latenciesNanos = new long[totalRequests];
        AtomicInteger success = new AtomicInteger();
        AtomicInteger failures = new AtomicInteger();

        ExecutorService exec = useVirtualThreads
                ? Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("vt-", 0).factory())
                : Executors.newFixedThreadPool(concurrency);

        Semaphore permits = new Semaphore(concurrency);
        CountDownLatch done = new CountDownLatch(totalRequests);

        long globalStart = System.nanoTime();

        // Precompute unique IDs for first 'concurrency' tasks if requested
        long[] preIds = new long[concurrency];
        if (uniqueIds) {
            for (int i = 0; i < concurrency; i++) preIds[i] = 1 + i % idRangeUpper; // 1..idRangeUpper
            // (simple unique mapping; adjust/shuffle if you want pure uniqueness)
        }

        for (int i = 0; i < totalRequests; i++) {
            final int idx = i;
            exec.submit(() -> {
                try {
                    permits.acquire();
                    long reportId = uniqueIds && idx < concurrency
                            ? preIds[idx]
                            : 1 + ThreadLocalRandom.current().nextLong(idRangeUpper);

                    long start = System.nanoTime();
                    // JPA findById is sufficient for read test
                    repo.findById(reportId).ifPresentOrElse(
                            r -> success.incrementAndGet(),
                            () -> failures.incrementAndGet()
                    );
                    long end = System.nanoTime();
                    latenciesNanos[idx] = end - start;
                } catch (Throwable t) {
                    failures.incrementAndGet();
                } finally {
                    permits.release();
                    done.countDown();
                }
            });
        }

        done.await();
        long globalEnd = System.nanoTime();
        exec.shutdown();

        // Metrics
        double totalSeconds = (globalEnd - globalStart) / 1_000_000_000.0;
        LongSummaryStatistics stats = Arrays.stream(latenciesNanos).summaryStatistics();

        // percentiles
        long[] sorted = Arrays.stream(latenciesNanos).sorted().toArray();
        long p50 = percentile(sorted, 0.50);
        long p95 = percentile(sorted, 0.95);
        long p99 = percentile(sorted, 0.99);

        LoadTestResult result = new LoadTestResult();
        result.setConcurrency(concurrency);
        result.setTotalRequests(totalRequests);
        result.setSuccessCount(success.get());
        result.setFailureCount(failures.get());
        result.setDurationSeconds(totalSeconds);
        result.setThroughputRps(totalRequests / totalSeconds);
        result.setMinMs(nanosToMs(stats.getMin()));
        result.setMaxMs(nanosToMs(stats.getMax()));
        result.setAvgMs(nanosToMs((long) (stats.getAverage())));
        result.setP50Ms(nanosToMs(p50));
        result.setP95Ms(nanosToMs(p95));
        result.setP99Ms(nanosToMs(p99));
        result.setUsedVirtualThreads(useVirtualThreads);
        result.setIdRangeUpper(idRangeUpper);

        return result;
    }

    private static long percentile(long[] sorted, double p) {
        if (sorted.length == 0) return 0L;
        int index = (int)Math.ceil(p * sorted.length) - 1;
        index = Math.min(Math.max(index, 0), sorted.length - 1);
        return sorted[index];
    }

    private static double nanosToMs(long nanos) {
        return nanos / 1_000_000.0;
    }
}
