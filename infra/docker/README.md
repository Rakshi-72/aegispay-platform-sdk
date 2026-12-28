# Hardened Container Builds, SBOM & Vulnerability Scanning

## Build JVM Image (Temurin 25 LTS)
```bash
mvn -B -ntp clean package
docker build -f ../aegispay-platform-sdk/infra/docker/Dockerfile.jvm -t aegispay/payment-edsa-svc:jvm .
```

## Build Native Image (Mandrel / GraalVM)
```bash
mvn -B -ntp package -Dnative -Dquarkus.native.container-build=true
docker build -f ../aegispay-platform-sdk/infra/docker/Dockerfile.native -t aegispay/payment-edsa-svc:native .
```

## CycloneDX SBOM & Trivy Gate
```bash
mvn -B -ntp org.cyclonedx:cyclonedx-maven-plugin:2.9.1:makeAggregateBom
trivy image --severity HIGH,CRITICAL --exit-code 1 aegispay/payment-edsa-svc:jvm
trivy sbom target/bom.json --severity HIGH,CRITICAL --exit-code 1
```
*(Verify plugin/scanner versions against your org's approved mirror before enabling in CI.)*
