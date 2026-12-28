# Runbook: Webhook DLQ Inspection & Pure-EDA Replay

1. **Detect:** Alert `AegisKafkaConsumerLagHigh` or new records on `aegis.webhook.dlq.v1`.
2. **Inspect:** Read `WebhookDeliveryV1` from `aegis.webhook.dlq.v1` and note `tenantId`, `deliveryId`, `attempt`, and `lastError`.
   - If `lastError` contains `SSRF blocked`: **do NOT replay**; investigate the tenant's configured webhook URL for security abuse.
   - If `lastError` is `HTTP 5xx` / timeout: confirm the merchant endpoint has recovered.
3. **Replay (zero HTTP endpoints required):** Publish a `WebhookReplayCommandV1` Avro message onto `aegis.webhook.replay.cmd.v1` keyed by `tenantId:deliveryId` with `commandId`, `tenantId`, `deliveryId`, `requestedBy`, and `requestedAtEpochMs`.
4. **Verify:** Confirm `AUDIT` log `action=WEBHOOK_REPLAY outcome=STARTED` followed by `action=WEBHOOK_DELIVER outcome=SUCCESS`.
