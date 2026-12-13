# Repository guidance

Follow [`AGENTS.md`](../AGENTS.md) for verified behavior, privacy boundaries, and validation commands. Treat checked-in source and Gradle configuration as authoritative; older snapshots and videos may show unimplemented behavior.

Before documenting or modifying a feature, verify that it is wired into `WizardViewModel` and the active query/indexing flow. In particular, GitHub Models auth is currently incomplete, hybrid/BM25 retrieval and security scanning are not wired into the request path, and cloud prompts can contain source snippets.