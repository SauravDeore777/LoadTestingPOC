package com.example.POC.seeder;

import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Random;

@Component
public class DataSeeder implements CommandLineRunner {

    private final JdbcTemplate jdbc;

    public DataSeeder(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(String... args) {
        // Ensure table exists (works even with JPA ddl-auto=update)
        jdbc.execute("""
            CREATE TABLE IF NOT EXISTS report (
                report_id BIGINT PRIMARY KEY,
                user_id BIGINT NOT NULL,
                report_status VARCHAR(32),
                agri_status VARCHAR(32),
                mfi_status VARCHAR(32),
                commercial_status VARCHAR(32)
            )
        """);

        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM report", Long.class);
        if (count != null && count >= 10_000) return;

        System.out.println("Seeding 10,000 reports...");
        jdbc.execute("TRUNCATE TABLE report");

        String[] statuses = {"NEW", "PENDING", "APPROVED", "REJECTED", "HOLD"};
        Random rnd = new Random(42);

        // Batch insert in chunks of 1000 for speed
        int batchSize = 1000;
        for (int start = 1; start <= 10_000; start += batchSize) {
            int end = Math.min(start + batchSize - 1, 10_000);
            StringBuilder sb = new StringBuilder("INSERT INTO report (report_id, user_id, report_status, agri_status, mfi_status, commercial_status) VALUES ");
            for (int id = start; id <= end; id++) {
                String rs = statuses[rnd.nextInt(statuses.length)];
                String ag = statuses[rnd.nextInt(statuses.length)];
                String mf = statuses[rnd.nextInt(statuses.length)];
                String cm = statuses[rnd.nextInt(statuses.length)];
                long userId = 1 + rnd.nextInt(3000);
                sb.append("(").append(id).append(",")
                        .append(userId).append(",")
                        .append("'").append(rs).append("',")
                        .append("'").append(ag).append("',")
                        .append("'").append(mf).append("',")
                        .append("'").append(cm).append("')");
                if (id < end) sb.append(",");
            }
            jdbc.update(sb.toString());
        }
        System.out.println("Seeding complete.");
    }
}
