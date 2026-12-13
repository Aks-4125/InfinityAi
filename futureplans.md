# InfinityAI — Future Plans

> **Planning document, not a status report.** Some feasibility statements and component references below predate the current `:reasoning-core` integration. Verify current behavior against `AGENTS.md` and `ARCHITECTURE.md`; do not treat proposed phases or checkboxes as implemented.

## Agent Mode with Tool Calling

### Background

InfinityAI currently operates as a **single-shot Q&A system**: user asks a question → RAG retrieves context → LLM generates one response. There is no agentic loop where the LLM can autonomously decide to call tools (read a file, search code, run a command, etc.) and iterate on results before producing a final answer.

**Goal**: Introduce **Agent Mode with Tool Calling** so the LLM can:
1. Decide which tools to invoke based on the user's query
2. Execute those tools and observe results
3. Iterate (multi-step reasoning) until a final answer is ready

---

### Feasibility Analysis

| Aspect | Current State | Agent-Ready? |
|--------|--------------|--------------|
| Backend abstraction | `ReasoningBackend` interface, `ReasoningEngine` dispatcher | ✅ Clean plugin point |
| Pipeline | `QueryOrchestrator.execute()` — single-pass | ⚠️ Needs agentic loop |
| Prompt system | `StructuredPrompt` + `PromptRenderer` (XML tags) | ⚠️ Needs tool schema injection |
| Ollama API | Uses `/api/generate` (text completion) | ⚠️ Must switch to `/api/chat` for tool calling |
| GitHub Models API | OpenAI-compatible chat endpoint | ✅ Already supports tool calling |
| Streaming UI | Token-by-token `Flow<ReasoningChunk>` | ✅ Can emit intermediate tool-call status |
| Config | `AppConfig` from YAML | ✅ Can add `agentMode: true` flag |
| KMP constraint | Must work on both JVM Desktop + Android | ⚠️ Limits native process execution |

**Verdict: Agent mode is achievable.** The `ReasoningBackend` abstraction and `QueryOrchestrator` pipeline provide clean extension points.

---

### Implementation Approaches

#### Option A: In-House Implementation (Best for control + privacy)

Build a custom agent loop directly in the `:reasoning-core` module. Keeps everything KMP-compatible, offline-capable, and under full control.

##### Architecture

```
User Query → QueryOrchestrator → AgentPlanner → ReasoningBackend (LLM)
                                      ↑                    ↓
                                 tool result         tool_call response
                                      ↑                    ↓
                                 ToolExecutor ← ToolRegistry [read_file, search_code, list_files, ...]
```

##### New Components

| File | Module | Purpose |
|------|--------|---------|
| `Tool.kt` | `:reasoning-core` | `interface Tool { name, description, parameters, execute() }` |
| `ToolRegistry.kt` | `:reasoning-core` | Registry of available tools with JSON schema generation |
| `ToolExecutor.kt` | `:reasoning-core` | Executes tool calls, enforces timeouts & sandboxing |
| `AgentLoop.kt` | `:reasoning-core` | Agentic loop: prompt → LLM → parse tool calls → execute → re-prompt |
| `AgentConfig.kt` | `:reasoning-core` | Config: max iterations, timeout, enabled tools |
| `ReadFileTool`, `SearchCodeTool`, `ListFilesTool` | `:composeApp` | Concrete tool implementations |

##### Agent Loop Flow

```
1. User sends query
2. QueryOrchestrator builds initial prompt WITH tool definitions
3. LLM responds with either:
   a. Final text answer → stream to UI, done
   b. Tool call(s) → parse function name + args
4. ToolExecutor runs the requested tool(s)
5. Results appended to conversation as "tool" role messages
6. Re-send to LLM (go to step 3)
7. Max iterations guard (default: 5) prevents infinite loops
```

##### Ollama API Migration Required

**Current**: `/api/generate` (text completion, no tool support)  
**Required**: `/api/chat` with `tools` parameter

```json
POST /api/chat
{
  "model": "qwen2.5-coder:7b",
  "messages": [
    {"role": "system", "content": "..."},
    {"role": "user", "content": "Find all TODO comments in the project"}
  ],
  "tools": [
    {
      "type": "function",
      "function": {
        "name": "search_code",
        "description": "Search for patterns in the codebase",
        "parameters": {
          "type": "object",
          "properties": {
            "query": {"type": "string", "description": "Search pattern"},
            "file_pattern": {"type": "string", "description": "File glob filter"}
          },
          "required": ["query"]
        }
      }
    }
  ],
  "stream": true
}
```

##### Initial Tool Set

| Tool | Description | Safety Level |
|------|-------------|-------------|
| `read_file` | Read a file's content by path | 🟢 Safe (read-only) |
| `list_files` | List files in a directory | 🟢 Safe |
| `search_code` | Grep/regex search across codebase | 🟢 Safe |
| `get_file_outline` | Get classes/functions in a file | 🟢 Safe |
| `write_file` | Write/modify a file | 🟡 Requires confirmation |
| `run_command` | Execute a shell command | 🔴 Requires explicit approval |

##### Pros & Cons

| ✅ Pros | ❌ Cons |
|---------|---------|
| Full control over agent behavior | More code to write & maintain |
| Works 100% offline with Ollama | Must handle tool-call parsing edge cases |
| No external dependencies | Need to build UI for tool-call visibility |
| Privacy-first (no data leaves machine) | |
| KMP-compatible | |

---

#### Option B: Open-Source Frameworks

##### 1. Koog (JetBrains) — ⭐ Best Fit

| Property | Value |
|----------|-------|
| **Repo** | [github.com/JetBrains/koog](https://github.com/JetBrains/koog) |
| **Language** | Pure Kotlin, KMP-compatible |
| **License** | Apache 2.0 |
| **Tool Calling** | Built-in, annotation-based + class-based tool definitions |
| **LLM Providers** | OpenAI, Ollama, Anthropic, DeepSeek, Google, OpenRouter |
| **MCP Support** | Yes — Model Context Protocol for tool management |
| **Agent Workflows** | Graph-based workflows, custom strategies |
| **Observability** | OpenTelemetry integration |

**Integration approach**: Add `koog` as a Gradle dependency. Use Koog's built-in Ollama provider or wrap existing `ReasoningBackend`. Define tools using Koog's tool API.

```kotlin
// Example with Koog
val agent = AIAgent(provider = OllamaProvider("qwen2.5-coder:7b")) {
    tools {
        tool("read_file", "Read a file's content") {
            parameter("path", StringType, "File path")
            execute { args -> fileReader(args["path"] as String) ?: "File not found" }
        }
    }
}
```

##### 2. LangChain4j

| Property | Value |
|----------|-------|
| **Repo** | [github.com/langchain4j/langchain4j](https://github.com/langchain4j/langchain4j) |
| **Language** | Java (Kotlin-friendly via JVM) |
| **License** | Apache 2.0 |
| **Tool Calling** | `@Tool` annotation on methods |
| **Providers** | OpenAI, Ollama, Azure, many more |
| **⚠️ Limitation** | **JVM-only — will NOT work on Android or other KMP targets** |

##### 3. Spring AI

JVM-only, Spring-dependent. Only relevant if a backend server is added later.

---

#### Option C: GitHub / Microsoft Free & Open-Source

##### 1. GitHub Models API (Already in codebase!)

`GitHubModelsBackend` already connects to the OpenAI-compatible endpoint. Tool calling is natively supported — just needs the `tools` parameter added to requests.

| Property | Value |
|----------|-------|
| **Endpoint** | `https://models.github.ai/inference/chat/completions` |
| **Models** | GPT-4o, GPT-4o-mini, Llama, Mistral (free tier) |
| **Tool Calling** | ✅ Fully supported (OpenAI-compatible format) |
| **Cost** | Free with GitHub PAT (rate-limited) |
| **Privacy** | ⚠️ Cloud-based — code sent to Microsoft/GitHub servers |

##### 2. Microsoft Semantic Kernel

| Property | Value |
|----------|-------|
| **Repo** | [github.com/microsoft/semantic-kernel](https://github.com/microsoft/semantic-kernel) |
| **Language** | C#, Python, **Java** (no native Kotlin) |
| **License** | MIT |
| **Agent Framework** | Full agent orchestration with plugins |
| **⚠️ Limitation** | Significant dependency weight, not KMP-compatible |

##### 3. Azure AI Agent Service

Cloud-hosted agent service from Microsoft. Requires Azure subscription. Not open-source but has a free tier. Overkill for a local-first app.

##### 4. GitHub Copilot Extensions (Experimental)

- [github.com/features/copilot/extensions](https://github.com/features/copilot/extensions)
- Allows building "skills" that Copilot can invoke
- Would position InfinityAI as a Copilot Extension rather than standalone

---

### Recommendation Matrix

| Criteria | In-House (A) | Koog (B1) | LangChain4j (B2) | GitHub Models (C1) | Semantic Kernel (C2) |
|----------|:---:|:---:|:---:|:---:|:---:|
| KMP Compatible | ✅ | ✅ | ❌ JVM only | ✅ | ❌ JVM only |
| Offline / Local | ✅ | ✅ | ✅ | ❌ Cloud | ❌ Cloud |
| Privacy-First | ✅ | ✅ | ✅ | ⚠️ | ⚠️ |
| Effort to Integrate | Medium | Low | Medium | Low | High |
| Maintenance Burden | High | Low | Medium | Low | High |
| Tool Calling Quality | You control | Excellent | Good | Excellent | Excellent |
| Production Readiness | You decide | Active (JetBrains) | Mature | Preview | Stable |

---

### Recommended Strategy

**Hybrid approach**: Build a thin in-house agent loop (Option A) for the core abstraction, use Koog (Option B1) for rapid development, and leverage GitHub Models (Option C1) for cloud users.

#### Phase 1 — Foundation (In-House Core)
- [ ] Define `Tool` interface and `ToolRegistry` in `:reasoning-core`
- [ ] Implement 3 read-only tools: `read_file`, `search_code`, `list_files`
- [ ] Add `AgentLoop` that wraps `ReasoningEngine` with tool-call parsing
- [ ] Switch Ollama from `/api/generate` to `/api/chat`
- [ ] Add `tools` parameter to `GitHubModelsBackend` requests
- [ ] Add `agentMode: true` to `AppConfig`

#### Phase 2 — UI Integration
- [ ] Show tool calls in chat as collapsible "Agent Action" blocks (like Thinking UI)
- [ ] Add progress indicators for multi-step agent execution
- [ ] User confirmation dialog for write/execute tools

#### Phase 3 — Advanced (Optional, Koog)
- [ ] Evaluate replacing custom `AgentLoop` with Koog for richer workflows
- [ ] Add MCP support for external tool servers
- [ ] Add `write_file` and `run_command` tools with safety gates

#### Phase 4 — PR Code Review

##### Approach 1: Manual Diff Paste (Quick Win — No Backend Changes)

User manually gets the diff and pastes it into the chat for AI review. Works with **both** GitHub Models and Ollama today with zero implementation effort.

**End-user workflow:**
```bash
# Option A: Local branch diff
git diff main..feature-branch

# Option B: GitHub CLI
gh pr diff 123

# Option C: GitHub web UI → "Files changed" tab → copy
```
Then paste the diff into InfinityAI chat and ask for a review.

**Implementation (minimal):**
- [ ] Add a system prompt hint to auto-detect pasted diffs and format reviews with severity levels
- [ ] Add a "Paste Diff for Review" quick-action button in chat UI (optional UX polish)
- [ ] Document context window limits per backend (Ollama models ~200-800 lines, GitHub Models/GPT-4o ~128K tokens)

| ✅ Pros | ⚠️ Limitations |
|---------|----------------|
| Works today, zero code changes | Manual copy-paste steps |
| Both backends supported | Large diffs may exceed Ollama context window |
| Privacy-friendly — user controls what's shared | Cannot post review comments back to GitHub |
| No PAT required | |

##### Approach 2: Automated PR Link Review (Requires Agent Mode — Phase 1)

User shares a GitHub PR link (e.g., `https://github.com/owner/repo/pull/123`) and the AI fetches the diff automatically using a PAT with pull request permissions, then reviews it.

**Requires:** Agent Mode (Phase 1) + GitHub PAT with `repo` or `pull_request` scope.

**Architecture:**
```
User pastes PR link → URL Parser → GitHub API Client (PAT auth)
                                         ↓
                                   GET /repos/{owner}/{repo}/pulls/{n}/files
                                         ↓
                                   Diff injected into prompt → LLM reviews
                                         ↓
                              (Optional) POST review comments back to PR
```

**Implementation:**
- [ ] Create `GitHubPrTool` implementing `Tool` interface (from Phase 1)
  - Parse PR URLs → extract `owner`, `repo`, `pr_number`
  - Fetch diff via GitHub REST API using existing Ktor client + PAT
  - Return structured diff content for LLM context
- [ ] Register `GitHubPrTool` in `ToolRegistry`
- [ ] Add optional "post review comments" capability (requires PAT with write scope)
- [ ] Handle large PRs: paginate files, summarize per-file, or split into chunks

| ✅ Pros | ⚠️ Limitations |
|---------|----------------|
| Seamless UX — just paste a link | Requires PAT with PR permissions |
| Can post review comments back | Cloud-only (GitHub API call required) |
| Works with both backends for the AI review | Depends on Agent Mode (Phase 1) |
| Access to PR metadata (description, comments) | |

**Backend compatibility:**

| Capability | GitHub Models | Ollama |
|------------|:---:|:---:|
| Fetch PR via GitHub API | ✅ | ✅ |
| AI review quality | ⭐⭐⭐⭐⭐ (GPT-4o) | ⭐⭐⭐ (model-dependent) |
| Large diff handling | ✅ (128K context) | ⚠️ Context window limited |
| Post comments back to PR | ✅ | ✅ |
