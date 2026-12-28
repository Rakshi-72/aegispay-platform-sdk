# AegisPay Platform Contracts

Single source of truth for OpenAPI 3.1, AsyncAPI 3.1, Avro `.avsc`, and Protobuf v3 contracts.

Requires `aegispay-platform-bom` installed locally (`mvn install`).
```powershell
spectral.cmd lint --ruleset .spectral.yaml openapi/*.yaml asyncapi/*.yaml
buf lint proto
mvn -B -ntp clean install
```
