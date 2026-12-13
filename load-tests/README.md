# Load tests (k6)

Two [k6](https://grafana.com/docs/k6/) scripts run against the Docker Compose stack through
nginx (HTTPS, the same path as the browser). k6 runs in a container (`grafana/k6`, compose
profile `loadtest`), so nothing has to be installed.

```bash
docker compose up -d --build --wait
docker compose --profile loadtest run --rm k6 run /scripts/catalog.js
docker compose --profile loadtest run --rm k6 run /scripts/orders.js
```

On Git Bash for Windows, prefix the `run` commands with `MSYS_NO_PATHCONV=1` so `/scripts/...`
is not rewritten into a Windows path.

| Script | What it does | Pass criteria |
|---|---|---|
| `catalog.js` | Anonymous browsing: ramps to 50 virtual users for 70 s; each iteration searches with random name, category, price range and sort, then opens one product. | < 1 % failed requests, p95 < 500 ms |
| `orders.js` | Contention: 50 virtual users make 1 500 checkout attempts of **one** product with stock 1 000. It creates its own product (demo admin) and registers its own customer, so the demo data is not touched; the product is deactivated at the end. | Every answer is 201 or 409, the stock ends at 0 and never below, units sold = orders placed, p95 < 1 s |

`orders.js` accepts `STOCK`, `ATTEMPTS` and `P95_MS` (`-e STOCK=200`). CI runs it with 200 units
and 300 attempts after the smoke tests, as a correctness check.

## Results

Measured on 2026-12-13 on a laptop (Intel Core Ultra 5 125H, 32 GB RAM, Windows 11,
Docker Desktop with 18 CPUs and 2 GB of memory for the containers). k6, nginx, the backend
(1 GB limit, 20 DB connections) and PostgreSQL all ran on the same machine, so the numbers
show the shape of the behaviour, not a production capacity.

| Script | Requests | Throughput | Latency | Errors |
|---|---|---|---|---|
| `catalog.js` | 142 713 | 2 038 req/s | median 18 ms, p95 40 ms | 0 % |
| `orders.js` | 1 500 orders | 252 req/s | median 143 ms, p95 418 ms | 0 % (1 000 placed, 500 sold out) |

The order test is the worst case on purpose: every request updates the same product row, so
the conditional `UPDATE ... WHERE stock >= :quantity` serializes them on that row's lock.
Result: stock 1 000 → 0, exactly 1 000 orders and 1 000 units sold, no oversell and no error
other than the expected 409. Orders for different products do not wait for each other.
