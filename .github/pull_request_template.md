## Ticket
- ID: R____
- Priority: P0 | P1 | P2
- Risk Tier: T1 | T2 | T3
- GitHub Issue: Closes #____ (required; use `Closes`, `Fixes`, or `Resolves`)

## Objective
- What problem does this PR solve?

## Scope
- What is included in this PR?

## Non-goals
- What is intentionally not included?

## Files Changed
- List high-level areas changed.

## Verification
- Commands run:
  - `...`
- Results:
  - ...
- Not tested:
  - ...

## Risk
- Regression risks and mitigations.

## SLO Impact
- Which runtime SLOs are affected (if any), and expected impact.

## Rollback
- How to safely disable or revert this change.

## Release Notes
- User-facing summary for changelog.
- If no user-facing impact, explain why.

## Fork Compliance Checklist (for new forks only)
If you are creating a new fork of this project, ensure the following:
- [ ] **App Identity**: Changed app name from "Aniyomi" to your fork name
- [ ] **App Icon**: Replaced launcher icon assets with fork-specific icons
- [ ] **Application ID**: Changed `applicationId` in `app/build.gradle.kts` from `xyz.rayniyomi` to your unique ID
- [ ] **Update Checker**: Configured `AppUpdateChecker.kt` to point to your fork's repository
- [ ] **Crash Reporting**: Either removed Firebase Crashlytics or configured your own `google-services.json`

See [CONTRIBUTING.md](../CONTRIBUTING.md) Forks section for details.
