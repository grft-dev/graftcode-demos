# Loyalty Rewards Engine — Ruby, exposed via Graftcode Gateway

A **plain Ruby** loyalty-points service. Four public class methods, no Sinatra, no
Rails, no routes, no controllers, no OpenAPI. Graftcode Gateway analyses the Ruby
module and exposes the public methods as a strongly-typed client any app can call.

> **Owner:** @Akshat111111

## Prerequisites

- **Docker** — the gateway image bundles Ruby 3.3 and `gg`; nothing else is needed.
- *(Optional)* a **Project Key** from <https://portal.graftcode.com/> to register
  the service on the Graftcode portal.

## Exposed API — `LoyaltyRewardsEngine`

Exactly four **public class methods** (Ruby `snake_case`). Every helper is a
`private_class_method` and the numeric rule constants are declared privately, so
Vision shows precisely these four methods and nothing else.

| Method | Signature | Param types | Returns |
| --- | --- | --- | --- |
| `earn_points` | `earn_points(order_amount, tier)` | `Float`, `String` | `Integer` |
| `tier_for` | `tier_for(lifetime_points)` | `Integer` | `String` |
| `redeem_value` | `redeem_value(points)` | `Integer` | `Float` |
| `redeemable?` | `redeemable?(points, order_amount)` | `Integer`, `Float` | `Boolean` |

The types come from the YARD `@param` / `@return` tags in
[`lib/loyalty_rewards_engine.rb`](lib/loyalty_rewards_engine.rb): the gateway reads
them and emits real `Float` / `String` / `Integer` / `Boolean` types in Vision
instead of `any`.

### Rules

- **Tiers** (lifetime points): `Bronze >= 0`, `Silver >= 1000`, `Gold >= 5000`,
  `Platinum >= 20000`.
- **Earn multipliers**: Bronze ×1.0, Silver ×1.5, Gold ×2.0, Platinum ×3.0
  (unknown tier falls back to Bronze). Result is rounded to a whole point.
- **Point value**: `1 point = 0.01`; `redeem_value` is rounded to cents.
- **Redeemable**: `points >= 100` **and** `redeem_value(points) <= order_amount`.

Worked request/response pairs live in [`examples/`](examples/README.md).

## Steps

1. **Run the tests** (they execute during the image build):

   ```bash
   docker build -f Dockerfile.test -t loyalty-rewards-engine:test .
   ```

2. **Start the gateway** (WebSocket + Vision) on <http://localhost:8080>:

   ```bash
   docker compose up --build
   ```

3. **Open Graftcode Vision** at <http://localhost:8080/GV> — the four methods with
   their typed parameters and return types, a **Try it out** button, and the
   RubyGems install command.

Local endpoints (container `80` → host `8080`):

| URL | Purpose |
| --- | --- |
| `ws://localhost:8080/ws` | WebSocket endpoint the Graft client connects to |
| `http://localhost:8080/GV` | Graftcode Vision UI |
| `http://localhost:8080/status` | Gateway status |

### Call it from another app (RubyGems consumer)

1. In **Vision → RubyGems**, copy the generated `gem install ...` command — every
   gateway gets its own registry URL:

   ```bash
   gem install graft-rubygems-loyalty-rewards-engine -v "<VERSION>" \
     --source <REGISTRY_URL_FROM_VISION>
   ```

2. Set the host **before the first call**:

   ```ruby
   require "graft_rubygems_loyalty_rewards_engine"

   GraftConfig.host = "ws://localhost:8080/ws"   # set BEFORE the first call

   puts LoyaltyRewardsEngine.earn_points(100.0, "Gold")   # => 200
   puts LoyaltyRewardsEngine.tier_for(12_500)             # => Gold
   puts LoyaltyRewardsEngine.redeem_value(1_234)          # => 12.34
   puts LoyaltyRewardsEngine.redeemable(1_000, 100.0)     # => true  (server method: redeemable?)
   ```

   A complete runnable consumer is in
   [`examples/ruby_consumer/`](examples/ruby_consumer/consumer.rb).

### Publish with a Project Key (stable registry URL)

Run the gateway with your Project Key and a fixed `--gatewayName` to register the
service on the portal and get a **stable registry URL** that survives redeploys:

```bash
$env:GRAFTCODE_PROJECT_KEY="YOUR_PROJECT_KEY"   # PowerShell
docker compose up --build                       # after uncommenting the command:/environment: block
```

The gateway then appears at <https://gateways.graftcode.com/>.

> **Captured with `--projectKey`** (Project ID `019eb6e2-ef80-7ea0-a331-25e430c3b2e1`)
> - Gateway name: **loyalty-rewards-engine**
> - Example stable registry URL: `https://grft.dev/019eb6e2-ef80-7ea0-a331-25e430c3b2e1__graftcode`
> - `--gatewayName` (find-or-create) keeps this URL identical on redeploy, so the
>   `gem install` command never changes. **Your** URL will differ — copy it from
>   Vision → RubyGems.

## Vision screenshots

<details>
<summary>Public surface (exactly four methods)</summary>

<img src="screenshots/vision-methods.png?v=2" alt="Graftcode Vision — method tree (exactly four methods)" width="900"/>

<img src="screenshots/Graftcode%20Vision%20portal.png" alt="Graftcode Vision — public surface" width="900"/>

</details>

<details>
<summary>Case 1 — <code>earn_points(order_amount, tier)</code></summary>

`order_amount = 100`, `tier = "Gold"` (×2.0) → `200`.

<img src="screenshots/GV%201.png?v=2" alt="earn_points" width="900"/>

</details>

<details>
<summary>Case 2 — <code>tier_for(lifetime_points)</code></summary>

`lifetime_points = 100` is below the Silver threshold (1 000) → `Bronze`.

<img src="screenshots/GV%202.png?v=2" alt="tier_for" width="900"/>

</details>

<details>
<summary>Case 3 — <code>redeem_value(points)</code></summary>

Currency value at `1 point = 0.01`, rounded to cents. `points = 50` → `0.5`.

<img src="screenshots/GV%203.png?v=2" alt="redeem_value" width="900"/>

</details>

<details>
<summary>Case 4 — <code>redeemable?(points, order_amount)</code></summary>

`points >= 100` **and** `redeem_value(points) <= order_amount`. With `points = 50`
the minimum balance is not met → `false`.

<img src="screenshots/GV%204.png?v=2" alt="redeemable?" width="900"/>

</details>

## Why this matters

- **One module, no plumbing.** Gateway turns `LoyaltyRewardsEngine` into a callable
  Graft; there is no router, controller, or hand-written schema to keep in sync.
- **Strong typing, stated once.** The YARD `@param` / `@return` tags are the only
  type source, and they surface as real `Float` / `String` / `Integer` types in
  Vision — no more `any`.
- **Any language.** The same Graft is installable from RubyGems, npm, NuGet, Maven,
  PyPI, Packagist or MCP — because the contract lives in the gateway, not in a
  framework.

## Gotchas & Cleanup

- **Unknown tiers fall back to Bronze.** A typo like `"diamond"` silently earns the
  ×1.0 multiplier instead of raising.
- **Inputs are not validated.** `order_amount`, `lifetime_points` and `points` are
  coerced with `to_f` / `to_i`, so non-numeric or negative values become `0` rather
  than erroring — validate at the boundary if real money is involved.
- **`redeemable?` crosses the wire as `redeemable`** (the trailing `?` is dropped).
- **Cleanup:** stop and remove the container:

  ```bash
  docker compose down
  ```

---

Reference: [Graftcode — Expose a Ruby backend](https://docs.graftcode.com/quick-start/expose-backend/ruby)
