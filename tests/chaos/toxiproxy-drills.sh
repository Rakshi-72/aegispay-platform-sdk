#!/usr/bin/env bash
set -euo pipefail

# Toxiproxy chaos drill helpers (requires Toxiproxy listening on :8474).
# Usage: bash tests/chaos/toxiproxy-drills.sh <risk-timeout|redis-down|kafka-pause|reset>

TOXIPROXY_URL="${TOXIPROXY_URL:-http://localhost:8474}"
ACTION="${1:-help}"

case "$ACTION" in
  risk-timeout)
    echo "==> Injecting 350ms latency on risk_grpc proxy (exceeds 200ms @Timeout in payment-edsa-svc)"
    curl -sf -X POST "$TOXIPROXY_URL/proxies/risk_grpc/toxics" \
      -H 'Content-Type: application/json' \
      -d '{"name":"risk_slow","type":"latency","stream":"downstream","attributes":{"latency":350,"jitter":50}}'
    echo "Expected: GrpcRiskClientAdapter triggers @Timeout -> @Fallback applying FailurePolicy (SOFT_REVIEW)."
    ;;
  redis-down)
    echo "==> Dropping Redis proxy bandwidth to 0 (simulates Redis outage)"
    curl -sf -X POST "$TOXIPROXY_URL/proxies/redis/toxics" \
      -H 'Content-Type: application/json' \
      -d '{"name":"redis_cut","type":"timeout","stream":"downstream","attributes":{"timeout":0}}'
    echo "Expected: risk-soa-svc degrades to L1 Caffeine + MongoDB without dropping scoring RPCs."
    ;;
  kafka-pause)
    echo "==> Cutting Kafka proxy (simulates broker outage)"
    curl -sf -X POST "$TOXIPROXY_URL/proxies/kafka/toxics" \
      -H 'Content-Type: application/json' \
      -d '{"name":"kafka_cut","type":"timeout","stream":"downstream","attributes":{"timeout":0}}'
    echo "Expected: payment-edsa-svc commits payments + outbox_events cleanly; relay drains once restored."
    ;;
  reset)
    echo "==> Removing injected toxics"
    for spec in "risk_grpc:risk_slow" "redis:redis_cut" "kafka:kafka_cut"; do
      proxy="${spec%%:*}"
      toxic="${spec##*:}"
      curl -sf -X DELETE "$TOXIPROXY_URL/proxies/${proxy}/toxics/${toxic}" || true
    done
    ;;
  *)
    echo "Usage: $0 <risk-timeout|redis-down|kafka-pause|reset>"
    exit 1
    ;;
esac
