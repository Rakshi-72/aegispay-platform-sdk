import http from "k6/http";
import { check, sleep } from "k6";

// Run against Envoy gateway (or direct payment-edsa-svc with BASE_URL=http://localhost:8081):
//   k6 run -e BASE_URL=http://localhost:8081 -e TENANT_ID=merchant-a tests/load/payments-smoke.js
const BASE_URL = __ENV.BASE_URL || "http://localhost:8081";
const TENANT_ID = __ENV.TENANT_ID || "merchant-a";
const TOKEN = __ENV.AUTH_TOKEN || "";

export const options = {
  stages: [
    { duration: "15s", target: 20 },
    { duration: "30s", target: 50 },
    { duration: "15s", target: 0 },
  ],
  thresholds: {
    http_req_failed: ["rate<0.01"],
    http_req_duration: ["p(95)<150", "p(99)<250"],
  },
};

export default function () {
  const idemKey = `k6-${__VU}-${__ITER}-${Date.now()}`;
  const headers = {
    "Content-Type": "application/json",
    "X-Tenant-Id": TENANT_ID,
    "Idempotency-Key": idemKey,
    "X-Correlation-Id": `corr-${idemKey}`,
  };
  if (TOKEN) {
    headers["Authorization"] = `Bearer ${TOKEN}`;
  }

  const payload = JSON.stringify({
    amount: { amount: "50.00", currency: "USD" },
    customerId: `cust-k6-${__VU}`,
    paymentMethodToken: "tok_visa_4242",
    merchantOrderId: `ord-${idemKey}`,
  });

  const createRes = http.post(`${BASE_URL}/v2/payments`, payload, { headers });
  const created = check(createRes, {
    "POST /v2/payments is 201": (r) => r.status === 201,
    "v2 schemaVersion is 2": (r) => r.json("schemaVersion") === 2,
  });

  if (created) {
    const paymentId = createRes.json("paymentId");
    const getRes = http.get(`${BASE_URL}/v2/payments/${paymentId}`, { headers });
    check(getRes, { "GET /v2/payments/{id} is 200": (r) => r.status === 200 });
  }
  sleep(0.05);
}
