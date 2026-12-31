# Architecture — Expense Policy Engine

## 1. System overview

```
┌────────────────────────────┐
│        Claude Desktop      │
│  (or Cursor, any MCP host) │
└──────────────┬─────────────┘
               │  stdio (MCP)
        ┌──────▼───────┐
        │  mcp-remote  │  bridges stdio → Streamable HTTP
        └──────┬───────┘
               │  HTTP  POST http://localhost:8080/mcp
┌──────────────▼──────────────────────────────────────┐
│              Graftcode Gateway  (gg)                 │
│                                                      │
│  • analyzes expense-policy-engine-1.0.0.jar          │
│  • exposes public methods as MCP tools               │
│  • speaks JSON-RPC (initialize / tools/list / call)  │
│  • registers in the portal project via --projectKey  │
└──────────────┬──────────────────────────────────────┘
               │  in-process Java call
┌──────────────▼──────────────────────────────────────┐
│         expense.ExpensePolicyEngine                  │
│   public static  ⇒ MCP tools (3)                     │
│   private static ⇒ hidden helpers                    │
└──────────────────────────────────────────────────────┘
```

There is **no** MCP server, no tool schema, and no RPC plumbing in the repository — the Gateway
derives all of it from the compiled public surface.

## 2. Container & ports

```
host :8080 ──▶ container :80   Gateway RPC + MCP (/mcp) + Vision WebSocket + Vision UI (/GV)
host :8081 ──▶ container :81   Gateway HTTP stack (status/health)
```

The project key arrives at runtime as `GC_PROJECT_KEY` (from `.env` via docker-compose) and is
passed as `--projectKey`; it is never baked into the image.

## 3. Build pipeline

```
Dockerfile (multi-stage)
 ├─ stage "build"  : maven:3.9-eclipse-temurin-21
 │     COPY pom.xml, src → mvn -B clean package   (JUnit suite runs here)
 └─ stage "runtime": maven:3.9-eclipse-temurin-21
       COPY expense-policy-engine-1.0.0.jar
       install gg  (wget the .deb from GitHub releases over HTTPS, then dpkg -i)
       CMD gg --modules …jar [--projectKey "$GC_PROJECT_KEY"]

Dockerfile.test  : maven:3.9-eclipse-temurin-21 + src → mvn -B test  (BUILD SUCCESS == green)
```

## 4. Tool surface (public vs private)

```
ExpensePolicyEngine
 ├─ PUBLIC  (⇒ MCP tools, exactly 3)
 │    getPolicyLimit(country, category) → double      (unknown input ⇒ error)
 │    evaluateExpense(employeeName, country, category, amount, preApproved) → String
 │    requiresReceipt(country, category, amount) → boolean   (unknown input ⇒ error)
 └─ PRIVATE (hidden from the tool list)
      baseLimit(category) · countryMultiplier(country) · isKnownCountry · isKnownCategory
      normalize · money · round
```

## 5. `evaluateExpense` decision flow

```
                  ┌───────────────────────────────┐
                  │ normalize(employeeName) empty? │──yes──▶ DECLINED - invalid employee name
                  └───────────────┬───────────────┘
                                  │no
                  ┌───────────────▼───────────────┐
                  │ known country?                 │──no───▶ DECLINED - unsupported country: …
                  └───────────────┬───────────────┘
                                  │yes
                  ┌───────────────▼───────────────┐
                  │ known category?                │──no───▶ DECLINED - unsupported category: …
                  └───────────────┬───────────────┘
                                  │yes
                  ┌───────────────▼───────────────┐
                  │ round(amount) > 0?             │──no───▶ DECLINED - invalid amount: …
                  └───────────────┬───────────────┘
                                  │yes
                  ┌───────────────▼───────────────┐
                  │ round(amount) ≤ limit?         │──yes──▶ APPROVED - … within … limit of …
                  └───────────────┬───────────────┘
                                  │no
                  ┌───────────────▼───────────────┐
                  │ preApproved && amount ≤ 2×limit│──yes─▶ APPROVED - … pre-approved above …
                  └───────────────┬───────────────┘
                                  │no
                                  ▼
                             DECLINED - … exceeds … limit of …
```

## 6. `requiresReceipt` flow

```
unknown country/category OR amount ≤ 0 ──▶ error (IllegalArgumentException)
LODGING or TRAVEL                       ──▶ true    (always)
amount ≥ 25.00                          ──▶ true
otherwise                               ──▶ false
```

## 7. Policy matrix — limits in USD

| Category \ Country | US | UK | DE | IN | SG | AU |
| --- | --- | --- | --- | --- | --- | --- |
| MEALS | 75.00 | 82.50 | 78.75 | 30.00 | 86.25 | 82.50 |
| LODGING | 300.00 | 330.00 | 315.00 | 120.00 | 345.00 | 330.00 |
| TRAVEL | 1200.00 | 1320.00 | 1260.00 | 480.00 | 1380.00 | 1320.00 |
| SOFTWARE | 500.00 | 550.00 | 525.00 | 200.00 | 575.00 | 550.00 |
| ENTERTAINMENT | 150.00 | 165.00 | 157.50 | 60.00 | 172.50 | 165.00 |
| OFFICE | 250.00 | 275.00 | 262.50 | 100.00 | 287.50 | 275.00 |

`GB` is accepted as an alias for `UK` (multiplier 1.10).

## 8. Chained agent flow (acceptance criterion)

```
agent → getPolicyLimit("US","MEALS")            → 75.0
agent → evaluateExpense("Jane Smith",           → "APPROVED - 60.00 within MEALS limit of
        "US","MEALS",60.0,false)                  75.00 for US"
```

The agent reads the limit from the first tool, then decides with the second — both backed by the
same Java logic.
