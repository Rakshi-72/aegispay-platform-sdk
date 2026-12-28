#!/usr/bin/env bash
set -euo pipefail

# Generates a local dev PKI inside infra/pki/generated/ (gitignored — NEVER commit private keys!).
# Supports zero-downtime dual-CA trust rotation via ca-bundle.pem (ca-v1 + ca-v2).

OUT_DIR="$(cd "$(dirname "$0")" && pwd)/generated"
OPENSSL_BIN="${OPENSSL_BIN:-openssl}"
DAYS_CA="${DAYS_CA:-365}"
DAYS_LEAF="${DAYS_LEAF:-90}"

mkdir -p "$OUT_DIR"

echo "==> Generating Root CA v1 and standby Root CA v2 (dual-CA rotation window)"
for ca in ca-v1 ca-v2; do
  "$OPENSSL_BIN" req -x509 -newkey rsa:2048 -nodes -sha256 -days "$DAYS_CA" \
    -subj "/O=AegisPay Dev/CN=AegisPay Root ${ca}" \
    -keyout "$OUT_DIR/${ca}.key" \
    -out "$OUT_DIR/${ca}.pem"
done

cat "$OUT_DIR/ca-v1.pem" "$OUT_DIR/ca-v2.pem" > "$OUT_DIR/ca-bundle.pem"

if command -v keytool >/dev/null 2>&1; then
  rm -f "$OUT_DIR/ca-bundle.p12"
  GRPC_TS_PASS="${AEGIS_GRPC_TRUSTSTORE_PASSWORD:-changeit}"
  keytool -importcert -noprompt -storetype PKCS12 -alias ca-v1 -file "$OUT_DIR/ca-v1.pem" -keystore "$OUT_DIR/ca-bundle.p12" -storepass "$GRPC_TS_PASS" >/dev/null
  keytool -importcert -noprompt -storetype PKCS12 -alias ca-v2 -file "$OUT_DIR/ca-v2.pem" -keystore "$OUT_DIR/ca-bundle.p12" -storepass "$GRPC_TS_PASS" >/dev/null
fi

issue_leaf() {
  local name="$1"
  local san="$2"
  local eku="$3"
  local ca="$4"
  local ext="$OUT_DIR/${name}.ext"

  cat > "$ext" <<EOF
basicConstraints=CA:FALSE
keyUsage=critical,digitalSignature,keyEncipherment
extendedKeyUsage=${eku}
subjectAltName=${san}
EOF

  "$OPENSSL_BIN" req -newkey rsa:2048 -nodes \
    -subj "/O=AegisPay Dev/CN=${name}" \
    -keyout "$OUT_DIR/${name}.key" \
    -out "$OUT_DIR/${name}.csr"

  "$OPENSSL_BIN" x509 -req -sha256 -days "$DAYS_LEAF" \
    -in "$OUT_DIR/${name}.csr" \
    -CA "$OUT_DIR/${ca}.pem" \
    -CAkey "$OUT_DIR/${ca}.key" \
    -CAcreateserial \
    -extfile "$ext" \
    -out "$OUT_DIR/${name}.pem"

  rm -f "$OUT_DIR/${name}.csr" "$ext"
}

echo "==> Issuing Envoy edge TLS 1.3 server cert and mTLS upstream client cert"
issue_leaf "envoy-server" "DNS:localhost,DNS:envoy,IP:127.0.0.1" "serverAuth" "ca-v1"
issue_leaf "envoy-client" "DNS:envoy,DNS:aegispay-edge-gateway" "clientAuth" "ca-v1"

echo "==> Issuing internal service mTLS leaf certs (serverAuth + clientAuth)"
issue_leaf "payment-edsa-svc" "DNS:localhost,DNS:payment-edsa-svc,DNS:aegispay-payment-edsa-svc,IP:127.0.0.1" "serverAuth,clientAuth" "ca-v1"
issue_leaf "ledger-edsa-svc" "DNS:localhost,DNS:ledger-edsa-svc,DNS:aegispay-ledger-edsa-svc,IP:127.0.0.1" "serverAuth,clientAuth" "ca-v1"
issue_leaf "risk-soa-svc" "DNS:localhost,DNS:risk-soa-svc,DNS:aegispay-risk-soa-svc,IP:127.0.0.1" "serverAuth,clientAuth" "ca-v1"
issue_leaf "notification-eda-svc" "DNS:localhost,DNS:notification-eda-svc,DNS:aegispay-notification-eda-svc,IP:127.0.0.1" "serverAuth,clientAuth" "ca-v2"

echo "==> Verifying leaf chains against dual-CA bundle"
for cert in envoy-server envoy-client payment-edsa-svc ledger-edsa-svc risk-soa-svc notification-eda-svc; do
  "$OPENSSL_BIN" verify -CAfile "$OUT_DIR/ca-bundle.pem" "$OUT_DIR/${cert}.pem"
done

echo "==> Done. Local dev PKI written to $OUT_DIR"
