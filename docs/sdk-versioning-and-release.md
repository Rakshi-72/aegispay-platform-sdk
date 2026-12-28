# SDK Versioning & Release (GitHub Packages — Free for Public Repos)

`aegispay-platform-sdk` publishes immutable semantic-version releases (`0.1.0`, `0.2.0`, ...) to **GitHub Packages** (`https://maven.pkg.github.com/rakshi-72/aegispay-platform-sdk`), which is free with unlimited storage/transfer for public repositories.

## How to Cut a Release
Either push a `v*` tag on `main`:
```powershell
git tag v0.1.0
git push origin v0.1.0
```
Or trigger **Actions → `release-sdk` → Run workflow** and enter `0.1.0`.

The workflow verifies the full build (`mvn clean verify`), sets the reactor version, deploys all `com.aegispay:*` artifacts using the built-in `GITHUB_TOKEN`, and creates a GitHub Release.

## One-Time Cross-Repo Access Setup (After First `v0.1.0` Publish)
GitHub Packages requires explicit read access for each consuming repo's `GITHUB_TOKEN`:
1. Open `aegispay-platform-sdk` → **Packages**.
2. For each published package (or org package settings), open **Package settings → Manage Actions access → Add repository**.
3. Grant **Read** access to:
   - `aegispay-payment-edsa-svc`
   - `aegispay-ledger-edsa-svc`
   - `aegispay-risk-soa-svc`
   - `aegispay-notification-eda-svc`

## Pinning Microservices to a Release
Update `<parent><version>` in each service's `pom.xml` from `0.1.0-SNAPSHOT` to `0.1.0` (Renovate groups all `com.aegispay:*` bumps into one `aegispay-internal-sdk` PR). Once pinned to a non-SNAPSHOT version, each service's `ci.yml` downloads artifacts straight from GitHub Packages instead of building `_sdk/`.

## Local Development Authentication
GitHub Packages Maven registry requires authentication even for public packages. Either:
- Run `mvn clean install` locally inside `aegispay-platform-sdk` (no token required), **or**
- Add a classic `read:packages` token under `<server><id>github</id></server>` in `~/.m2/settings.xml`.
