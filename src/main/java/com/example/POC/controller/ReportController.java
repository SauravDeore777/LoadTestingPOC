package com.example.POC.controller;// ReportController.java



import com.example.POC.entity.Report;
import com.example.POC.repo.ReportRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

@RestController
@RequestMapping("/api/report")
public class ReportController {

    private final ReportRepository repo;
    private final ObjectMapper mapper = new ObjectMapper();

    public ReportController(ReportRepository repo) {
        this.repo = repo;
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getOne(@PathVariable long id) {
        Optional<Report> r = repo.findById(id);
        return r.<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> insertOne() {
        Report r = new Report();
        r.setUserId(ThreadLocalRandom.current().nextLong(1, 700L * 20 + 1));
        r.setReportId(ThreadLocalRandom.current().nextLong(1, 1_000_000_000L));
        r.setReportStatus("NEW");
        r.setAgriStatus("PENDING");
        r.setMfiStatus("PENDING");
        r.setCommercialStatus("PENDING");

        // ~5KB JSON payload (JsonNode -> jsonb)
        ObjectNode root = mapper.createObjectNode();
        StringBuilder sb = new StringBuilder();
        while (sb.length() < 5 * 1024) sb.append("X1234567890");
        root.put("blob", sb.toString());
        root.put("ts", System.currentTimeMillis());
        r.setPayloadJson(root);

        Report saved = repo.save(r);
        return ResponseEntity.ok(saved.getId());
    }
}
