package com.example.opentel;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "otel.logs.exporter=none",
        "otel.metrics.exporter=none",
        "otel.traces.exporter=none"
})
class OpenTelApplicationTests {

    @Test
    void contextLoads() {
    }
}
