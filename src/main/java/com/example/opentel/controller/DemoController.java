package com.example.opentel.controller;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.metrics.DoubleHistogram;
import io.opentelemetry.api.metrics.LongCounter;
import io.opentelemetry.api.metrics.Meter;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.ThreadContext;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

@RestController
@RequestMapping("/api")
public class DemoController {

    private static final Logger log = LogManager.getLogger(DemoController.class);
    private static final AttributeKey<String> ENDPOINT_KEY = AttributeKey.stringKey("demo.endpoint");
    private static final AttributeKey<String> STATUS_KEY = AttributeKey.stringKey("demo.status");

    private final Tracer tracer;
    private final LongCounter requestCounter;
    private final DoubleHistogram requestDurationMs;

    public DemoController(OpenTelemetry openTelemetry) {
        this.tracer = openTelemetry.getTracer("com.example.opentel.demo");
        Meter meter = openTelemetry.getMeter("com.example.opentel.demo");

        this.requestCounter = meter
                .counterBuilder("demo.requests.total")
                .setDescription("Total number of demo endpoint requests")
                .setUnit("{request}")
                .build();

        this.requestDurationMs = meter
                .histogramBuilder("demo.request.duration")
                .setDescription("Duration of demo endpoint processing")
                .setUnit("ms")
                .build();
    }

    @GetMapping("/hello")
    public Map<String, Object> hello(@RequestParam(defaultValue = "world") String name) {
        long startNanos = System.nanoTime();
        ThreadContext.put("demo.user", name);
        try {
            log.info("Processing hello request for name={}", name);
            requestCounter.add(1, Attributes.of(ENDPOINT_KEY, "/api/hello", STATUS_KEY, "ok"));
            return Map.of("message", "Hello, " + name + "!");
        } finally {
            double elapsedMs = (System.nanoTime() - startNanos) / 1_000_000.0;
            requestDurationMs.record(elapsedMs, Attributes.of(ENDPOINT_KEY, "/api/hello"));
            ThreadContext.remove("demo.user");
        }
    }

    @GetMapping("/work")
    public Map<String, Object> work() {
        long startNanos = System.nanoTime();
        Span span = tracer.spanBuilder("demo.simulated_work").startSpan();
        try (Scope scope = span.makeCurrent()) {
            int delayMs = ThreadLocalRandom.current().nextInt(50, 250);
            span.setAttribute("work.delay_ms", delayMs);
            log.info("Starting simulated work with delay={}ms", delayMs);
            Thread.sleep(delayMs);
            log.info("Completed simulated work");
            requestCounter.add(1, Attributes.of(ENDPOINT_KEY, "/api/work", STATUS_KEY, "ok"));
            return Map.of("status", "completed", "delayMs", delayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Work interrupted");
            log.error("Simulated work interrupted", e);
            requestCounter.add(1, Attributes.of(ENDPOINT_KEY, "/api/work", STATUS_KEY, "error"));
            return Map.of("status", "interrupted");
        } finally {
            double elapsedMs = (System.nanoTime() - startNanos) / 1_000_000.0;
            requestDurationMs.record(elapsedMs, Attributes.of(ENDPOINT_KEY, "/api/work"));
            span.end();
        }
    }

    @GetMapping("/error")
    public ResponseEntity<Map<String, String>> error() {
        RuntimeException ex = new RuntimeException("Simulated failure for OpenTelemetry verification");
        Span.current().recordException(ex);
        Span.current().setStatus(StatusCode.ERROR, ex.getMessage());
        log.error("Error endpoint triggered", ex);
        requestCounter.add(1, Attributes.of(ENDPOINT_KEY, "/api/error", STATUS_KEY, "error"));
        return ResponseEntity.internalServerError()
                .body(Map.of("error", ex.getMessage()));
    }
}
