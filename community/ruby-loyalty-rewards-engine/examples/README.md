# Request / Response pairs

Every call below is a `request` → `response` pair exactly as it appears in
**Graftcode Vision → Try it out** (and as the generated RubyGems Graft returns).
All four methods are **public class methods**; there is no HTTP route, controller
or JSON schema hand-written anywhere.

Gateway endpoint used by the examples: `ws://localhost:8080/ws`
(container port 80 mapped to host 8080 via `docker-compose.yml`).

---

## 1. `earn_points(order_amount, tier) → Integer`

Points earned for an order, scaled by tier multiplier
(Bronze ×1.0, Silver ×1.5, Gold ×2.0, Platinum ×3.0).

```json
{ "method": "earn_points", "request": { "order_amount": 100.0, "tier": "Bronze"   }, "response": 100 }
{ "method": "earn_points", "request": { "order_amount": 100.0, "tier": "Silver"   }, "response": 150 }
{ "method": "earn_points", "request": { "order_amount": 100.0, "tier": "Gold"     }, "response": 200 }
{ "method": "earn_points", "request": { "order_amount": 100.0, "tier": "Platinum" }, "response": 300 }
{ "method": "earn_points", "request": { "order_amount": 99.99, "tier": "Silver"   }, "response": 150 }
{ "method": "earn_points", "request": { "order_amount": 100.0, "tier": "diamond"  }, "response": 100 }
```

## 2. `tier_for(lifetime_points) → String`

Tier name for a lifetime point balance: Bronze `>= 0`, Silver `>= 1000`,
Gold `>= 5000`, Platinum `>= 20000`.

```json
{ "method": "tier_for", "request": { "lifetime_points": 0       }, "response": "Bronze"   }
{ "method": "tier_for", "request": { "lifetime_points": 999     }, "response": "Bronze"   }
{ "method": "tier_for", "request": { "lifetime_points": 1000    }, "response": "Silver"   }
{ "method": "tier_for", "request": { "lifetime_points": 5000    }, "response": "Gold"     }
{ "method": "tier_for", "request": { "lifetime_points": 20000   }, "response": "Platinum" }
{ "method": "tier_for", "request": { "lifetime_points": 1000000 }, "response": "Platinum" }
```

## 3. `redeem_value(points) → Float`

Currency value of a point balance (1 point = 0.01), rounded to cents.

```json
{ "method": "redeem_value", "request": { "points": 0    }, "response": 0.0   }
{ "method": "redeem_value", "request": { "points": 100  }, "response": 1.0   }
{ "method": "redeem_value", "request": { "points": 250  }, "response": 2.5   }
{ "method": "redeem_value", "request": { "points": 1234 }, "response": 12.34 }
```

## 4. `redeemable?(points, order_amount) → Boolean`

`true` when the balance is at least `100` points **and** its redeem value does
not exceed the order amount.

```json
{ "method": "redeemable?", "request": { "points": 100,  "order_amount": 50.0  }, "response": true  }
{ "method": "redeemable?", "request": { "points": 1000, "order_amount": 100.0 }, "response": true  }
{ "method": "redeemable?", "request": { "points": 99,   "order_amount": 50.0  }, "response": false }
{ "method": "redeemable?", "request": { "points": 100,  "order_amount": 0.5   }, "response": false }
```

---

## Local sanity check (no gateway needed)

The same logic can be exercised from a plain Ruby consumer; see
[`ruby_consumer/`](ruby_consumer) for the full Graft consumer that talks to the
running gateway over `ws://localhost:8080/ws`.
