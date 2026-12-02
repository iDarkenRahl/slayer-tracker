# Slayer Tracker development guidance

- Use the RuneLite official API/client Javadocs, built-in Slayer source, and Plugin Hub requirements before changing integrations. No reflection, polling external services, game automation or private client internals.
- Standalone project. Active Goals repository is a read-only design reference. Never change it or publish changes to GitHub without explicit approval.
- Sidebar only. Match Active Goals fonts, brown/gold palette, compact 10/7 pixel padding, expandable cards, separators and aligned values. Use Title Case labels; no all-caps headings. Confirm destructive operations.
- Never conflate task credits with individual monster deaths. Clearly distinguish observed, inferred and unknown outcomes. Do not invent historical counts or infer skipped tasks from a points decrease alone. Do not calculate, collect, persist, display or export Average Task Size, First Assignment, or Last Assignment.
- Keep game/client reads on the client thread and Swing UI updates on the EDT. Recheck the account/profile identity before writes and import/reset. Preserve data on corruption. Treat Wiki aliases as incomplete reference data.
- Before changes, inspect relevant code and propose a scoped plan. After changes, run build/tests and report specific pass/fail counts, remaining unknowns and live-client cases. Do not claim release readiness based only on mock tests. Keep dependency changes separately justified.
- Maintain CHANGELOG.md for RuneLite Plugin Hub release notes. Record user-facing changes under Unreleased as they are made; when preparing a version, move the relevant entries under its version heading. Use a Changelog title, version headings and concise bullet points, newest first. Do not present unverified releases as published.
