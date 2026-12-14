# .github

GitHub Actions (ADR-014, ADR-015, usage in `docs/ci.md`).
- Build logic lives once: `actions/setup-kmp`, `reusable-build-*.yml`, `scripts/ci/`. Entry workflows only parse triggers.
- Least privilege (`permissions:` per job). PR-triggered builds get no secrets and never write the Gradle cache;
  untrusted text reaches the shell only via `env`.
- The only required check is the gate `Checks passed`; don't use workflow-level `paths:` filters.
- Build numbers are reserved only by `reusable-next-build-number.yml`.
- Keep `docs/ci.md` in sync with any workflow change.
