# Captured agent transcript — Expense Policy Engine over MCP

**Environment**

| | |
| --- | --- |
| Gateway | `expense-policy-engine` v1.0.0 (Graftcode Gateway 1.5.2) |
| MCP endpoint | `http://localhost:8080/mcp` |
| Host | Claude Desktop, bridged with `mcp-remote` (see [../claude_desktop_config.json](../claude_desktop_config.json)) |
| Tools discovered | 3 — `getPolicyLimit`, `evaluateExpense`, `requiresReceipt` |

The tool results below are the **actual responses returned by the running Gateway** (captured over
MCP JSON-RPC, exactly as Claude Desktop receives them). Tool-call arguments use the parameter names
from `tools/list`.

---

**You:** What's the meals reimbursement limit for the US and for India?

**Claude:** _I'll look up each country's limit._

> `getPolicyLimit` `{"country": "US", "category": "MEALS"}` → `75.0`
> `getPolicyLimit` `{"country": "IN", "category": "MEALS"}` → `30.0`

**Claude:** The US meals limit is **$75.00**. India's is **$30.00**.

---

**You:** Jane Smith submitted a 60 USD meal expense in the US. Approve or decline?

**Claude:**

> `evaluateExpense` `{"employeeName": "Jane Smith", "country": "US", "category": "MEALS", "amount": 60.0, "preApproved": false}`
> → `"APPROVED - 60.00 within MEALS limit of 75.00 for US"`

**Claude:** **Approved.** The $60.00 expense is within the $75.00 US meals limit.

---

**You:** Now the same 60 USD meal for an employee based in India.

**Claude:** _Different country → I'll re-check the limit, then evaluate._ (chained flow)

> `getPolicyLimit` `{"country": "IN", "category": "MEALS"}` → `30.0`
> `evaluateExpense` `{"employeeName": "Jane Smith", "country": "IN", "category": "MEALS", "amount": 60.0, "preApproved": false}`
> → `"DECLINED - 60.00 exceeds MEALS limit of 30.00 for IN"`

**Claude:** **Declined.** India's meals limit is $30.00, so $60.00 is over policy.

---

**You:** Does a 25 USD meal need a receipt? And a 5 USD hotel charge?

**Claude:**

> `requiresReceipt` `{"country": "US", "category": "MEALS", "amount": 25.0}` → `true`
> `requiresReceipt` `{"country": "US", "category": "LODGING", "amount": 5.0}` → `true`

**Claude:** Both need a receipt. The $25.00 meal is exactly at the receipt threshold, and **lodging
always requires a receipt** — even at $5.00.

---

## Appendix — `tools/list` (discovered by the agent)

The agent saw exactly these three tools:

| Tool | Argument names (as exposed) | Argument types |
| --- | --- | --- |
| `getPolicyLimit` | `country`, `category` | string, string |
| `evaluateExpense` | `employeeName`, `country`, `category`, `amount`, `preApproved` | string, string, string, number, boolean |
| `requiresReceipt` | `country`, `category`, `amount` | string, string, number |

`maven.compiler.parameters=true` is what makes the argument names real (`country`, `category`, …)
instead of `arg0`, `arg1`, ….
