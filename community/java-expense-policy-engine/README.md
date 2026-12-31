# Expense Policy Engine (Java → MCP tools)

**A plain Java class — no Spring Boot, no annotations, no MCP server code — exposed by
Graftcode Gateway as three MCP tools that an AI agent (Claude Desktop) discovers and calls.**

> **Owner:** @Akshat111111

Companion to `loan-eligibility-engine`. That demo proves "no Spring Boot needed" but never
exercises the MCP endpoint; **this one closes that gap** — a real agent calling real Java business
logic through Graftcode.

## Why this matters

Graftcode Gateway reads a compiled JAR's `public static` methods and exposes each one
automatically — as a strongly-typed Graft **and** as an MCP tool. The tool manifest never drifts
from the code, because it *is* the code.

```
Traditional MCP server                 This demo (Graftcode Gateway)
─────────────────────────              ──────────────────────────────
MCP server code                        (none)
+ hand-written tool schemas            (none — generated from public methods)
+ hand-written JSON-RPC plumbing       (none — the Gateway does it)
+ keep schemas in sync with logic      (impossible to drift)
= 4 layers to maintain                 = 1 Java class
```

## Prerequisites

- **Docker Desktop** running (the only build/run path — a local JDK/Maven is optional)
- A free **project key** from <https://portal.graftcode.com/> — **optional** (see below)

The project key is optional: without it the Gateway still starts and serves the MCP endpoint; with
it, the Gateway also registers in your portal project. To use one:

```bash
cp .env.example .env      # a fresh clone has no .env (it is git-ignored)
# then edit .env and paste your key from https://portal.graftcode.com/ into GC_PROJECT_KEY
```

## Exposed API — 3 public methods = 3 MCP tools

| Tool | Parameters | Returns | Description |
| --- | --- | --- | --- |
| `getPolicyLimit` | `country: String`, `category: String` | `double` | Per-expense limit (USD) for a country/category |
| `evaluateExpense` | `employeeName: String`, `country: String`, `category: String`, `amount: double`, `preApproved: boolean` | `String` | `APPROVED - …` / `DECLINED - …` decision |
| `requiresReceipt` | `country: String`, `category: String`, `amount: double` | `boolean` | Whether a receipt is mandatory |

Every helper in [ExpensePolicyEngine.java](src/main/java/expense/ExpensePolicyEngine.java) is
`private static`, so the tool list is exactly these three. Unsupported input raises an explicit
`IllegalArgumentException` (e.g. `unknown country: FR`) instead of silently returning `0.0`/`false`,
so the agent is never misled.

<details>
<summary>Why the parameter names matter</summary>

`pom.xml` sets `maven.compiler.parameters=true`, so the module compiles with `-parameters` and the
Gateway reads the real argument names (`country`, `category`, …) instead of `arg0`/`arg1`.

</details>

## Policy rules

All monetary values are USD. Inputs are case-insensitive and trimmed.

- **Categories (base limit):** `MEALS` 75 · `LODGING` 300 · `TRAVEL` 1200 · `SOFTWARE` 500 ·
  `ENTERTAINMENT` 150 · `OFFICE` 250
- **Countries (multiplier):** `US` 1.00 · `UK`/`GB` 1.10 · `DE` 1.05 · `IN` 0.40 · `SG` 1.15 · `AU` 1.10
- **Limit** = `baseLimit(category) × countryMultiplier(country)`, rounded to 2 decimals.
- **Decision:** approved when `amount ≤ limit`; a *pre-approved* expense may go up to **2×** the limit.
  Amounts are rounded to cents before comparing, so `75.004` is `APPROVED` and `75.006` is `DECLINED`.
- **Receipts:** mandatory when `amount ≥ 25.00`, and **always** for `LODGING` and `TRAVEL`.

See [architecture.md](architecture.md) for the decision flow and full policy matrix.

## Steps

```bash
# 1. Build the image (runs the JUnit suite during the build) and start the Gateway
docker compose up --build

# 2. Readiness: wait for the startup summary (Gateway name + Vision / WebSocket endpoints)
docker compose logs -f expense-policy-engine
```

The Gateway listens on:

- `http://localhost:8080/mcp` — MCP endpoint (also Graftcode Vision WebSocket + Graft RPC)
- `http://localhost:8080/GV` — Graftcode Vision UI
- `http://localhost:8081/status` — health/status

### Verify the MCP endpoint

The Gateway speaks MCP over Streamable HTTP (JSON-RPC) at `POST /mcp`. It is session-based, so
call `initialize` first and reuse the returned `Mcp-Session-Id`.

```bash
BASE=http://localhost:8080/mcp
SID=$(curl -si "$BASE" \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -d '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"curl","version":"1.0"}}}' \
  | tr -d '\r' | awk -F': ' 'tolower($1)=="mcp-session-id"{print $2}')
echo "session=$SID"

# tools/list — returns exactly getPolicyLimit, evaluateExpense, requiresReceipt
curl -s "$BASE" -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" -H "Mcp-Session-Id: $SID" \
  -d '{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}'

# tools/call — returns "APPROVED - 60.00 within MEALS limit of 75.00 for US"
curl -s "$BASE" -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" -H "Mcp-Session-Id: $SID" \
  -d '{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"evaluateExpense","arguments":{"employeeName":"Jane Smith","country":"US","category":"MEALS","amount":60.0,"preApproved":false}}}'
```

A captured, verified session is in [examples/agent-transcript.md](examples/agent-transcript.md).

### Connect Claude Desktop

Claude Desktop only speaks **stdio**, so bridge to the HTTP endpoint with
[`mcp-remote`](https://www.npmjs.com/package/mcp-remote). Copy
[claude_desktop_config.json](claude_desktop_config.json) into your `claude_desktop_config.json`
(Claude → Settings → Developer → Edit Config), then restart Claude Desktop. It lists exactly
**3 tools**. Try:

> "Jane Smith submitted a 60 USD meal expense in the US. Is it within policy?"

> "What's the meal limit in India? Now evaluate a 40 USD meal for Jane Smith in India."

## Screenshots — Claude Desktop walkthrough

Captured from a live session: the Gateway registered in the Graftcode Portal, then Claude Desktop
discovered the three tools and called them.

**1. Gateway registered in the Graftcode Portal**

<img src="graftcode-portal.png" alt="Graftcode Portal showing the gateway and the expense-policy-engine module" width="720">

**2. MCP server connected in Claude Desktop** (`npx mcp-remote http://localhost:8080/mcp` → Running)

<img src="claude-passed.png" alt="Claude Desktop Local MCP servers showing expense-policy-engine Running" width="720">

**3. The tool enabled for the chat** (Plugins → Connectors → `expense-policy-engine`)

<img src="claude-graft-2.png" alt="Claude Desktop Plugins menu with the expense-policy-engine connector enabled" width="720">

**4. First call asks for permission** (Claude wants to use **Evaluate Expense**)

<img src="claude-graft-3.png" alt="Claude Desktop tool approval prompt for Evaluate Expense" width="720">

**5. Result — US meal approved** — *"Jane Smith's $60 meal expense is approved. It's within the US meals limit of $75."*

<img src="claude-graft-4.png" alt="Claude Desktop answer approving the 60 USD US meal expense" width="720">

**6. Chained flow — India meal declined** — Claude calls `getPolicyLimit` then `evaluateExpense`:
*"The meal limit in India is $30, so Jane Smith's $40 meal is declined for being $10 over."*

<img src="claude-graft-5.png" alt="Claude Desktop chained answer declining the 40 USD India meal expense" width="720">

## Examples

Request/response pairs in [`examples/`](examples):

| File | Shows |
| --- | --- |
| [01-getPolicyLimit-us-meals.json](examples/01-getPolicyLimit-us-meals.json) | US `MEALS` → `75.0` |
| [02-getPolicyLimit-in-lodging.json](examples/02-getPolicyLimit-in-lodging.json) | IN `LODGING` → `120.0` |
| [03-getPolicyLimit-gb-meals.json](examples/03-getPolicyLimit-gb-meals.json) | `GB` alias → `82.50` |
| [04-evaluateExpense-approved.json](examples/04-evaluateExpense-approved.json) | within limit → `APPROVED` |
| [05-evaluateExpense-at-limit.json](examples/05-evaluateExpense-at-limit.json) | boundary `amount == limit` → `APPROVED` |
| [06-evaluateExpense-declined.json](examples/06-evaluateExpense-declined.json) | over limit → `DECLINED` |
| [07-evaluateExpense-preapproved.json](examples/07-evaluateExpense-preapproved.json) | pre-approved up to 2× → `APPROVED` |
| [08-requiresReceipt-threshold.json](examples/08-requiresReceipt-threshold.json) | `25.00` → `true` |
| [09-requiresReceipt-small.json](examples/09-requiresReceipt-small.json) | small non-lodging → `false` |
| [10-requiresReceipt-lodging.json](examples/10-requiresReceipt-lodging.json) | `LODGING` always → `true` |

## Tests

The JUnit 5 suite runs **during the image build** (both `Dockerfile` and `Dockerfile.test`), so a
green build proves a green suite.

```bash
# Full build + tests (produces BUILD SUCCESS)
docker build -f Dockerfile.test -t expense-policy-engine:test .

# Or run the suite in the container and inspect the report
docker run --rm expense-policy-engine:test
```

Coverage: all decision branches and boundaries — limits, inclusive `amount == limit`, sub-cent
rounding, pre-approved 2× boundary, the `GB` alias, unsupported country/category, invalid amount,
case-insensitivity, and the receipt threshold.

## Gotchas / Cleanup

- The project key is injected at runtime via `.env`; it is **never** baked into the image. The
  container CMD passes it as `--projectKey` only when `GC_PROJECT_KEY` is set.
- Use port **8080**, not 8081, for the Vision UI / MCP: the Gateway's WebSocket backend shares the
  `--port` TCP port (mapped to 8080). `8081` is the secondary HTTP stack.
- Teardown: `docker compose down` (add `--rmi local` to drop the built image).

## Project layout

```
.
├── pom.xml                     # Java 21 + JUnit 5; maven.compiler.parameters=true
├── Dockerfile                  # 2-stage: build+test, then Graftcode Gateway runtime
├── Dockerfile.test             # test image (build + CMD both run the suite)
├── docker-compose.yml          # Gateway with GC_PROJECT_KEY, ports 8080/8081
├── .env / .env.example         # Graftcode project key (runtime, never baked in)
├── src/main/java/expense/ExpensePolicyEngine.java
├── src/test/java/expense/ExpensePolicyEngineTest.java
├── examples/                   # request/response pairs + verified agent transcript
├── claude_desktop_config.json  # mcp-remote bridge to the MCP endpoint
├── *.png                       # Claude Desktop + Graftcode Portal screenshots
├── architecture.md
└── README.md
```
