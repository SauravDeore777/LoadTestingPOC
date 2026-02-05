package com.example.POC.service;


import com.example.POC.dto.LoadTestResult;
import com.example.POC.entity.Report;
import com.example.POC.repo.ReportRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.time.Duration;
import java.util.Arrays;
import java.util.LongSummaryStatistics;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@Slf4j
public class LoadTestService {

    private final ReportRepository repo;
    private static final com.fasterxml.jackson.databind.ObjectMapper MAPPER =
            new com.fasterxml.jackson.databind.ObjectMapper();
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

    // src/main/java/com/example/POC/service/LoadTestService.java
    @Transactional
    public LoadTestResult runInsertTest(int concurrency,
                                        int totalRequests,
                                        boolean useVirtualThreads) throws InterruptedException {
        totalRequests = Math.max(totalRequests, concurrency);
        long[] latenciesNanos = new long[totalRequests];
        AtomicInteger success = new AtomicInteger();
        AtomicInteger failures = new AtomicInteger();

        ExecutorService exec = useVirtualThreads
                ? Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("vt-ins-", 0).factory())
                : Executors.newFixedThreadPool(concurrency);

        Semaphore permits = new Semaphore(concurrency);
        CountDownLatch done = new CountDownLatch(totalRequests);
        long globalStart = System.nanoTime();

        for (int i = 0; i < totalRequests; i++) {
            final int idx = i;
            exec.submit(() -> {
                try {
                    permits.acquire();
                    long start = System.nanoTime();

                    Report r = new Report();
                    r.setUserId(ThreadLocalRandom.current().nextLong(1, 700 * 20 + 1));
                    r.setReportId(ThreadLocalRandom.current().nextLong(1, 1_000_000));
                    r.setReportStatus("NEW");
                    r.setAgriStatus("PENDING");
                    r.setMfiStatus("PENDING");
                    r.setCommercialStatus("PENDING");
                    r.setPayloadJson(randomJson5KB());

                    repo.save(r);

                    success.incrementAndGet();
                    latenciesNanos[idx] = System.nanoTime() - start;
                } catch (Throwable t) {
                    failures.incrementAndGet();
                    // NEW: log only some failures to avoid spam
                    if (failures.get() <= 10) {
                        log.warn("Insert failed (sample #{})", failures.get(), t);
                    }
                } finally {
                    permits.release();
                    done.countDown();
                }
            });
        }

        done.await();
        exec.shutdown();
        long globalEnd = System.nanoTime();

        return summarize("insert", concurrency, totalRequests, latenciesNanos, success.get(), failures.get(),
                (globalEnd - globalStart) / 1_000_000_000.0, useVirtualThreads, 0);
    }

    @Transactional
    public LoadTestResult runUpdateTest(int concurrency,
                                        int totalRequests,
                                        boolean useVirtualThreads,
                                        long idRangeUpper) throws InterruptedException {

        totalRequests = Math.max(totalRequests, concurrency);
        long[] latenciesNanos = new long[totalRequests];
        AtomicInteger success = new AtomicInteger();
        AtomicInteger failures = new AtomicInteger();

        ExecutorService exec = useVirtualThreads
                ? Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("vt-upd-", 0).factory())
                : Executors.newFixedThreadPool(concurrency);

        Semaphore permits = new Semaphore(concurrency);
        CountDownLatch done = new CountDownLatch(totalRequests);
        long globalStart = System.nanoTime();

        for (int i = 0; i < totalRequests; i++) {
            final int idx = i;
            exec.submit(() -> {
                try {
                    permits.acquire();
                    long reportId = 1 + ThreadLocalRandom.current().nextLong(idRangeUpper);
                    long start = System.nanoTime();

                    repo.findById(reportId).ifPresentOrElse(r -> {
                        // simple status flip to simulate update workload
                        r.setReportStatus("UPDATED");
                        r.setAgriStatus("UPDATED");
                        r.setMfiStatus("UPDATED");
                        r.setCommercialStatus("UPDATED");
                        r.setPayloadJson(randomJson5KB());
                        repo.save(r);
                        success.incrementAndGet();
                        latenciesNanos[idx] = System.nanoTime() - start;
                    }, () -> {
                        // treat missing row as failure
                        failures.incrementAndGet();
                    });
                } catch (Throwable t) {
                    failures.incrementAndGet();
                    if (failures.get() <= 10) {
                        log.warn("Update failed (sample #{})", failures.get(), t);
                    }
                } finally {
                    permits.release();
                    done.countDown();
                }
            });
        }

        done.await();
        exec.shutdown();
        long globalEnd = System.nanoTime();

        return summarize("update", concurrency, totalRequests, latenciesNanos, success.get(), failures.get(),
                (globalEnd - globalStart) / 1_000_000_000.0, useVirtualThreads, idRangeUpper);
    }

    private static com.fasterxml.jackson.databind.JsonNode randomJson5KB() {
        var root = MAPPER.createObjectNode();
        // simple 5 KB filler
        var sb = new StringBuilder();
        while (sb.length() < 5 * 1024) sb.append("X1234567890");
        root.put("blob", sb.toString());
        root.put("ts", System.currentTimeMillis());
        return root;
    }

    @Transactional(readOnly = true)
    public LoadTestResult runMixedTest(int readConcurrency, int writeConcurrency,
                                       int readTotal, int writeTotal,
                                       boolean useVirtualThreads, long idRangeUpper) throws InterruptedException {

        readTotal = Math.max(readTotal, readConcurrency);
        writeTotal = Math.max(writeTotal, writeConcurrency);

        long[] latenciesNanos = new long[readTotal + writeTotal];
        AtomicInteger success = new AtomicInteger();
        AtomicInteger failures = new AtomicInteger();

        ExecutorService exec = useVirtualThreads
                ? Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("vt-mix-", 0).factory())
                : Executors.newFixedThreadPool(readConcurrency + writeConcurrency);

        Semaphore permits = new Semaphore(readConcurrency + writeConcurrency);
        CountDownLatch done = new CountDownLatch(readTotal + writeTotal);
        long globalStart = System.nanoTime();

        // readers
        for (int i = 0; i < readTotal; i++) {
            final int idx = i;
            exec.submit(() -> {
                try {
                    permits.acquire();
                    long id = 1 + ThreadLocalRandom.current().nextLong(idRangeUpper);
                    long start = System.nanoTime();
                    repo.findById(id).ifPresentOrElse(r -> success.incrementAndGet(), () -> failures.incrementAndGet());
                    latenciesNanos[idx] = System.nanoTime() - start;
                } catch (Throwable t) {
                    failures.incrementAndGet();
                } finally {
                    permits.release(); done.countDown();
                }
            });
        }

        // writers
        for (int i = 0; i < writeTotal; i++) {
            final int idx = readTotal + i;
            exec.submit(() -> {
                try {
                    permits.acquire();
                    long start = System.nanoTime();
                    Report r = new Report();
                    r.setUserId(ThreadLocalRandom.current().nextLong(1, 700 * 20 + 1));
                    r.setReportId(ThreadLocalRandom.current().nextLong(1, 1_000_000));
                    r.setReportStatus("NEW");
                    r.setAgriStatus("PENDING");
                    r.setMfiStatus("PENDING");
                    r.setCommercialStatus("PENDING");
                    r.setPayloadJson(randomJson5KB());
                    repo.save(r);
                    success.incrementAndGet();
                    latenciesNanos[idx] = System.nanoTime() - start;
                } catch (Throwable t) {
                    failures.incrementAndGet();
                } finally {
                    permits.release(); done.countDown();
                }
            });
        }

        done.await();
        exec.shutdown();
        long globalEnd = System.nanoTime();

        return summarize("mixed", readConcurrency + writeConcurrency, readTotal + writeTotal, latenciesNanos,
                success.get(), failures.get(), (globalEnd - globalStart)/1_000_000_000.0, useVirtualThreads, idRangeUpper);
    }

    private LoadTestResult summarize(String kind, int concurrency, int totalRequests, long[] latenciesNanos,
                                     int success, int failures, double totalSeconds,
                                     boolean usedVirtual, long idRangeUpper) {
        LongSummaryStatistics stats = Arrays.stream(latenciesNanos).summaryStatistics();
        long[] sorted = Arrays.stream(latenciesNanos).sorted().toArray();
        long p50 = percentile(sorted, 0.50), p95 = percentile(sorted, 0.95), p99 = percentile(sorted, 0.99);

        LoadTestResult r = new LoadTestResult();
        r.setTestKind(kind);
        r.setConcurrency(concurrency);
        r.setTotalRequests(totalRequests);
        r.setSuccessCount(success);
        r.setFailureCount(failures);
        r.setDurationSeconds(totalSeconds);
        r.setThroughputRps(totalRequests / totalSeconds);
        r.setMinMs(nanosToMs(stats.getMin()));
        r.setMaxMs(nanosToMs(stats.getMax()));
        r.setAvgMs(nanosToMs((long) stats.getAverage()));
        r.setP50Ms(nanosToMs(p50));
        r.setP95Ms(nanosToMs(p95));
        r.setP99Ms(nanosToMs(p99));
        r.setUsedVirtualThreads(usedVirtual);
        r.setIdRangeUpper(idRangeUpper);
        return r;
    }

}
