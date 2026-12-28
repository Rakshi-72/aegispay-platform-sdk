# Splunk SPL Cheat-Sheet (Optional `--profile splunk`)

AegisPay keeps **Loki + Tempo + Prometheus + Grafana** as the default lightweight stack, and optionally dual-ships the exact same vendor-neutral OTLP logs to **Splunk Enterprise** via the OTel Collector `splunk_hec` exporter (`infra/observability/otel-collector-splunk.yaml`). Zero Java code changes are needed.

## Running With Splunk Locally
1. In `infra/docker-compose.yml`, mount `./observability/otel-collector-splunk.yaml` into `otel-collector`.
2. Start with:
   ```powershell
   docker compose -f infra/docker-compose.yml --profile splunk up -d
   ```
3. Open Splunk Web at `http://localhost:8000` (user: `admin`, password: `ChangeMeLocal123!`).

## Useful SPL Queries

### 1. End-to-End Payment Trace by `correlationId`
```spl
sourcetype="aegispay:json" correlation_id="corr-12345"
| sort _time
| table _time service tenant_id event_code level message trace_id
```

### 2. Error Rate by Service & Tenant (Last 15 Minutes)
```spl
sourcetype="aegispay:json" earliest=-15m
| stats count as total, count(eval(level="ERROR")) as errors by service, tenant_id
| eval error_pct=round((errors/total)*100, 2)
| sort -error_pct
```

### 3. Track Deprecated `/v1` API Drain Before Sunset
```spl
sourcetype="aegispay:json" service="aegispay-payment-edsa-svc" api_version="v1"
| timechart span=1h count by tenant_id
```

### 4. Alert: Outbox Lag or Ledger Reconciliation Drift
```spl
sourcetype="aegispay:json" (event_code="LEDGER_DRIFT_DETECTED" OR event_code="OUTBOX_LAG_HIGH")
| stats count by service, event_code, tenant_id
```
