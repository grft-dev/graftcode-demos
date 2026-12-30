# Expense Policy Engine (Java + Graftcode Gateway + MCP)

> **Owner:** @Akshat111111

A plain Java business service — **no Spring Boot, no annotations, no MCP server code** — exposed
through **Graftcode Gateway** as three callable **MCP tools** that an AI agent (Claude Desktop)
can discover and invoke.

Companion to the `loan-eligibility-engine` demo. That demo proves "no Spring Boot needed" but never
exercises the MCP endpoint. **This demo closes that gap**: a real agent calling real Java business
logic through Graftcode.

---

## Why

Graftcode Gateway reads a compiled JAR's `public static` methods and exposes each one automatically —
as a strongly-typed Graft for app-to-app calls **and** as an MCP tool for AI agents. The tool
manifest never drifts from the code, because it *is* the code.

```
Traditional MCP server                 This demo (Graftcode Gateway)
─────────────────────────              ──────────────────────────────
MCP server code                        (none)
+ hand-written tool schemas            (none — generated from public methods)
+ hand-written JSON-RPC plumbing       (none — the Gateway does it)
+ keep schemas in sync with logic      (impossible to drift)
= you maintain 4 layers                = you maintain 1 Java class
```

---

## Exposed API — 3 public methods = 3 MCP tools

| Tool | Parameters | Returns | Description |
| --- | --- | --- | --- |
| `getPolicyLimit` | `country: String`, `category: String` | `double` | Per-expense limit (USD) for a country/category |
| `evaluateExpense` | `employeeName: String`, `country: String`, `category: String`, `amount: double`, `preApproved: boolean` | `String` | `APPROVED - …` / `DECLINED - …` decision |
| `requiresReceipt` | `country: String`, `category: String`, `amount: double` | `boolean` | Whether a receipt is mandatory |

Every helper in [ExpensePolicyEngine.java](src/main/java/expense/ExpensePolicyEngine.java) is
`private static`, so the tool list is exactly these three.

<details>
<summary>Why the parameter names matter</summary>

`pom.xml` sets `maven.compiler.parameters=true`. That compiles the module with `-parameters`, so the
Gateway reads the real argument names (`country`, `category`, `employeeName`, …) instead of
`arg0`/`arg1`. This is what lets Claude Desktop show *correct* parameter names and types.

</details>

## Policy rules

All monetary values are USD.

- **Categories (base limit):** `MEALS` 75 · `LODGING` 300 · `TRAVEL` 1200 · `SOFTWARE` 500 ·
  `ENTERTAINMENT` 150 · `OFFICE` 250
- **Countries (multiplier):** `US` 1.00 · `UK` 1.10 · `DE` 1.05 · `IN` 0.40 · `SG` 1.15 · `AU` 1.10
- **Limit** = `baseLimit(category) × countryMultiplier(country)`, rounded to 2 decimals.
- **Decision:** approved when `amount ≤ limit`; a *pre-approved* expense may go up to **2×** the limit.
- **Receipts:** mandatory when `amount ≥ 25.00`, and **always** for `LODGING` and `TRAVEL`.

Inputs are case-insensitive and trimmed.

See [architecture.md](architecture.md) for the full decision flow and policy matrix.

---

## Prerequisites

- **Docker Desktop** running (the only build/run path — a local JDK/Maven is optional)
- A free **project key** from <https://portal.graftcode.com/> (already wired into [.env](.env))

---

## Quick start

```bash
# 1. Build the image (runs the JUnit suite during the build) and start the Gateway
docker compose up --build

# Readiness: wait for the startup summary (Gateway name + Vision / WebSocket endpoints)
docker compose logs -f expense-policy-engine
```

The Gateway listens on:

- `http://localhost:8080/mcp` — **MCP endpoint** (also Graftcode Vision WebSocket + Graft RPC)
- `http://localhost:8080/GV` — Graftcode Vision UI
- `http://localhost:8081/status` — health/status

---

## Verify the MCP endpoint

The Gateway speaks MCP over Streamable HTTP (JSON-RPC) at `POST /mcp`. The endpoint is
session-based, so call `initialize` first and reuse the returned `Mcp-Session-Id`.

```bash
BASE=http://localhost:8080/mcp
SID=$(curl -si "$BASE" \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -d '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"curl","version":"1.0"}}}' \
  | tr -d '\r' | awk -F': ' 'tolower($1)=="mcp-session-id"{print $2}')
echo "session=$SID"
```

### `tools/list`

```bash
curl -s "$BASE" -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" -H "Mcp-Session-Id: $SID" \
  -d '{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}'
```

Returns exactly three tools — `getPolicyLimit`, `evaluateExpense`, `requiresReceipt` — with their
parameter names (`country`, `category`, `employeeName`, `amount`, `preApproved`) and JSON types.

### `tools/call`

```bash
curl -s "$BASE" -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" -H "Mcp-Session-Id: $SID" \
  -d '{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"evaluateExpense","arguments":{"employeeName":"Jane Smith","country":"US","category":"MEALS","amount":60.0,"preApproved":false}}}'
```

Returns `"APPROVED - 60.00 within MEALS limit of 75.00 for US"` (in `structuredContent.value`).

> Use the argument names exactly as returned by `tools/list` (`inputSchema`).

Handy routes on the same port: `GET /status` → `OK`, `GET /mcpport` → the MCP port (`80`).

A captured, verified session is in [examples/agent-transcript.md](examples/agent-transcript.md).

---

## Connect Claude Desktop

Claude Desktop only speaks **stdio**, so bridge to the HTTP endpoint with
[`mcp-remote`](https://www.npmjs.com/package/mcp-remote). Copy
[claude_desktop_config.json](claude_desktop_config.json) into your
`claude_desktop_config.json` (Claude → Settings → Developer → Edit Config):

```json
{
  "mcpServers": {
    "expense-policy-engine": {
      "command": "npx",
      "args": ["-y", "mcp-remote", "http://localhost:8080/mcp"]
    }
  }
}
```

Restart Claude Desktop. It will list exactly **3 tools**. Try:

> "Jane Smith submitted a 60 USD meal expense in the US. Is it within policy?"

> "What's the meal limit in India? Now evaluate a 40 USD meal for Jane Smith in India."

---

## Screenshots — Claude Desktop walkthrough

Captured from a live session: the Gateway registered in the Graftcode Portal, then Claude Desktop
discovered the three tools and called them.

**1. Gateway registered in the Graftcode Portal** — gateway `foolish-redwood` hosting the `expense-policy-engine` module.

<img src="Graftcode%20portal%20.png" alt="Graftcode Portal showing the foolish-redwood gateway and the expense-policy-engine module" width="720">

**2. MCP server connected in Claude Desktop** — *Local MCP servers → `expense-policy-engine`* is **Running** via `npx mcp-remote http://localhost:8080/mcp`.

<img src="claude%20passed.png" alt="Claude Desktop Local MCP servers showing expense-policy-engine Running" width="720">

**3. The tool is enabled for the chat** — *Plugins → Connectors → `expense-policy-engine`* toggled on.

<img src="Claude%20Graft%20-2.png" alt="Claude Desktop Plugins menu with the expense-policy-engine connector enabled" width="720">

**4. First call asks for permission** — Claude wants to use **Evaluate Expense** from `expense-policy-engine`.

<img src="Claude%20Graft-3.png" alt="Claude Desktop tool approval prompt for Evaluate Expense from expense-policy-engine" width="720">

**5. Result — US meal approved** — *"Jane Smith's $60 meal expense is approved. It's within the US meals limit of $75."*

<img src="Claude%20Graft%204.png" alt="Claude Desktop answer approving the 60 USD US meal expense" width="720">

**6. Chained flow — India meal declined** — Claude calls `getPolicyLimit` then `evaluateExpense`: *"The meal limit in India is $30, so Jane Smith's $40 meal is declined for being $10 over."*

<img src="Claude%20Graft%205.png" alt="Claude Desktop chained answer declining the 40 USD India meal expense" width="720">

---

## Examples

Request/response pairs in [`examples/`](examples):

| File | Shows |
| --- | --- |
| [01-getPolicyLimit-us-meals.json](examples/01-getPolicyLimit-us-meals.json) | US `MEALS` → `75.0` |
| [02-getPolicyLimit-in-lodging.json](examples/02-getPolicyLimit-in-lodging.json) | IN `LODGING` → `120.0` |
| [03-getPolicyLimit-unknown.json](examples/03-getPolicyLimit-unknown.json) | unknown country → `0.0` |
| [04-evaluateExpense-approved.json](examples/04-evaluateExpense-approved.json) | within limit → `APPROVED` |
| [05-evaluateExpense-at-limit.json](examples/05-evaluateExpense-at-limit.json) | boundary `amount == limit` → `APPROVED` |
| [06-evaluateExpense-declined.json](examples/06-evaluateExpense-declined.json) | over limit → `DECLINED` |
| [07-evaluateExpense-preapproved.json](examples/07-evaluateExpense-preapproved.json) | pre-approved up to 2× → `APPROVED` |
| [08-requiresReceipt-threshold.json](examples/08-requiresReceipt-threshold.json) | `25.00` → `true` |
| [09-requiresReceipt-small.json](examples/09-requiresReceipt-small.json) | small non-lodging → `false` |
| [10-requiresReceipt-lodging.json](examples/10-requiresReceipt-lodging.json) | `LODGING` always → `true` |

---

## Tests

The JUnit 5 suite runs **during the image build** (both `Dockerfile` and `Dockerfile.test`), so a
green build proves a green suite.

```bash
# Full build + tests (produces BUILD SUCCESS)
docker build -f Dockerfile.test -t expense-policy-engine:test .

# Or run the suite in the container and inspect the report
docker run --rm expense-policy-engine:test
```

Coverage: all decision branches and boundaries — limits, inclusive `amount == limit`,
pre-approved 2× boundary, unknown country/category, invalid amount, case-insensitivity, and the
receipt threshold.

---

## Project layout

```
.
├── pom.xml                     # Java 21 + JUnit 5; maven.compiler.parameters=true
├── Dockerfile                  # 2-stage: build+test, then Graftcode Gateway runtime
├── Dockerfile.test             # test-only image (BUILD SUCCESS == tests pass)
├── docker-compose.yml          # Gateway with GC_PROJECT_KEY, ports 8080/8081
├── .env / .env.example         # Graftcode project key (runtime, never baked in)
├── .dockerignore               # excludes target/ etc. from the build context
├── src/main/java/expense/ExpensePolicyEngine.java
├── src/test/java/expense/ExpensePolicyEngineTest.java
├── examples/                   # request/response pairs + verified agent transcript
├── claude_desktop_config.json  # mcp-remote bridge to the MCP endpoint
├── *.png                       # Claude Desktop + Graftcode Portal screenshots
├── architecture.md
└── README.md
```

## Notes

- The project key is injected at runtime via `.env`; it is **never** baked into the image
  (see `.dockerignore`). The container CMD passes it as `--projectKey` when `GC_PROJECT_KEY` is set.
- Use port **8080**, not 8081, for the Vision UI / MCP: the Gateway's WebSocket backend lives on
  the same TCP port as `--port` (mapped to 8080). 8081 is the secondary HTTP stack.
- The startup banner prints the Gateway name and the Vision / WebSocket endpoints; the **MCP
  endpoint is served on that same port** at `/mcp`, and its port is available at `GET /mcpport`.

## Verification status

Verified against the running Gateway (Graftcode Gateway 1.5.2):

| Check | Result |
| --- | --- |
| JUnit suite during image build | **34 tests, 0 failures — BUILD SUCCESS** |
| Gateway starts with `--projectKey` | registered as **`foolish-redwood`**; registry URL scoped to project id `019eb6e2-…` (no `projectKey` decode error) |
| `tools/list` | exactly **3 tools**, real parameter names (`country`, `category`, `employeeName`, `amount`, `preApproved`) |
| `tools/call` `getPolicyLimit(US, MEALS)` | `75.0` |
| `tools/call` `evaluateExpense(Jane Smith, US, MEALS, 60, false)` | `APPROVED - 60.00 within MEALS limit of 75.00 for US` |
| Chained flow: `getPolicyLimit(IN, MEALS)` → `evaluateExpense(Jane Smith, IN, MEALS, 60, false)` | `30.0` → `DECLINED - 60.00 exceeds MEALS limit of 30.00 for IN` |
| Claude Desktop agent flow | prompt *"Jane Smith submitted a 60 USD meal expense in the US. Is it within policy?"* → tool `Evaluate Expense` → *"approved. It's within the US meals limit of $75."* |
