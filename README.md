# OpenTelemetry Spring Boot + Log4j2 Demo

Spring Boot (`4.1.3`, Java 21) project wired with:

- **OpenTelemetry Spring Boot Starter** (`2.34.0`, via `opentelemetry-instrumentation-bom-alpha:2.34.0-alpha`) exporting **logs, metrics, and traces** over OTLP (`http/protobuf` to `http://localhost:4318`).
- **Log4j2** configured via [`log4j2.yml`](src/main/resources/log4j2.yml) (using Jackson 2 `jackson-databind` + `jackson-dataformat-yaml`, alongside Spring Boot 4's default Jackson 3) with:
  - `ConsoleAppender` (includes `trace_id`, `span_id`, and `trace_flags` via `opentelemetry-log4j-context-data-2.17-autoconfigure`)
  - `AppRollingFileAppender` (`logs/open-tel.log`, rolls daily / at 10 MB / on startup, gzip archived in `logs/archive/`, keeps up to 14 files per day and deletes archives older than 30 days)
  - `ErrorRollingFileAppender` (`logs/open-tel-error.log`, `ERROR` threshold filter, same rolling and retention strategy)
  - `OpenTelemetryAppender` (`opentelemetry-log4j-appender-2.17`) forwarding log events directly to the OpenTelemetry SDK -> collector
- **OpenTelemetry Collector** (`otel/opentelemetry-collector-contrib:0.167.0`) running in Docker via [`docker-compose.yml`](docker-compose.yml) with the `debug` exporter enabled so logs, metrics, and traces appear in container stdout.

## Run

1. Start the OpenTelemetry Collector:

   ```powershell
   docker compose up -d
   ```

2. Run the Spring Boot app:

   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

3. Generate telemetry:

   ```powershell
   curl "http://localhost:8080/api/hello?name=Alice"
   curl "http://localhost:8080/api/work"
   curl "http://localhost:8080/api/error"
   ```

4. Watch logs, metrics, and traces in the collector:

   ```powershell
   docker compose logs -f otel-collector
   ```

5. View logs in **Splunk**:
   - Open `http://localhost:8000` (username: `admin`, password: `changeme123`)
   - Go to **Search & Reporting** and run:
     ```spl
     index=main sourcetype="otel:log4j2"
     ```

   Metrics export every 10 seconds (`otel.metric.export.interval: 10000` in [`application.yml`](src/main/resources/application.yml)).
   Local rolling log files are written to `logs/open-tel.log` and `logs/open-tel-error.log`.

## Stop

```powershell
docker compose down
```
![img.png](img.png)
![img_1.png](img_1.png)