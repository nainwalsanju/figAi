# Fig AI — Ingredient Catalog & Sample Request API

A backend API for browsing ingredient products and requesting samples. Built with Spring Boot, Java 21, and SQLite.

---

## How to Run

**What you need:** JDK 21 and Maven 3.8+

**Start the API:**
```bash
mvn spring-boot:run
```

The API runs at **http://localhost:9090**

When it starts, it automatically:
1. Creates a SQLite database file (`figai.db`)
2. Loads the 10 sample products from `data/products.json`

> **First time?** Run `mvn clean install` first to download dependencies.

### Run with Docker

```bash
docker build -t figai-catalog .
docker run --rm -p 9090:9090 figai-catalog
```

Then open http://localhost:9090

---

## Test the Full Workflow (One Command)

Run everything with a single API call:

```bash
curl -X POST http://localhost:9090/api/v1/test/demo
```

This one request:
1. Loads products into the database
2. Searches for "smoothie" ingredients
3. Filters by category (Fruits), form (Powder), and certification (Organic)
4. Creates a sample request project
5. Adds a product to the project
6. Submits the project

You get back a JSON showing the result of each step.

---

## API Endpoints

### Browse Products

**List all products:**
```bash
curl http://localhost:9090/api/v1/products
```

**Search by keyword:**
```bash
curl "http://localhost:9090/api/v1/products?q=smoothie"
```

**Filter products:**
```bash
# By category
curl "http://localhost:9090/api/v1/products?category=Fruits"

# By form (partial match)
curl "http://localhost:9090/api/v1/products?form=powder"

# By certification
curl "http://localhost:9090/api/v1/products?certification=Organic"

# By max price
curl "http://localhost:9090/api/v1/products?maxPrice=30"

# Combine filters
curl "http://localhost:9090/api/v1/products?category=Fruits&form=powder&maxPrice=50"
```

**Sort results:**
```bash
curl "http://localhost:9090/api/v1/products?sortBy=price&sortDir=asc"
curl "http://localhost:9090/api/v1/products?sortBy=newest"
```

**Paginate:**
```bash
curl "http://localhost:9090/api/v1/products?page=0&size=5"
```

**Available filters:**
- `category` — exact match (e.g., "Fruits")
- `form` — partial match (e.g., "powder")
- `certification` — partial match (e.g., "Organic")
- `process` — partial match (e.g., "Freeze-Dried")
- `sourcing` — partial match on origin location
- `maxPrice` — maximum price per kg
- `maxMoq` — maximum minimum order quantity
- `q` — keyword search across all text fields

### Manage Projects

**Create a project:**
```bash
curl -X POST http://localhost:9090/api/v1/projects \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Summer Smoothie Launch",
    "requesterName": "Jane Smith",
    "requesterEmail": "jane@cpgbrand.com"
  }'
```

**Add a product to a project:**
```bash
curl -X POST http://localhost:9090/api/v1/projects/1/items \
  -H "Content-Type: application/json" \
  -d '{
    "productId": 1,
    "quantityKg": 25,
    "note": "For Q3 formula testing"
  }'
```

**Submit a project:**
```bash
curl -X POST http://localhost:9090/api/v1/projects/1/submit
```

**Other project endpoints:**
```bash
GET    /api/v1/products/{id}                     # Get single product
GET    /api/v1/products/categories               # List all categories
GET    /api/v1/projects                          # List all projects
GET    /api/v1/projects/{id}                     # Get project details
DELETE /api/v1/projects/{id}/items/{productId}   # Remove product from project
PATCH  /api/v1/projects/{id}/items/{productId}   # Update quantity
DELETE /api/v1/projects/{id}                     # Delete draft project
```

### API Documentation

Interactive docs available at: **http://localhost:9090/swagger-ui.html**

---

## React Frontend (Bonus)

A simple React app to browse products:

```bash
cd frontend
npm install
npm run dev
```

Opens at **http://localhost:5173**

---

## AI-Powered Search (Optional)

For semantic search using AI:

```bash
export OPENROUTER_API_KEY=your_key_here
mvn spring-boot:run
```

Then you can use:
```bash
# AI search - understands natural language
curl "http://localhost:9090/api/v1/products/ai-search?q=healthy+breakfast+smoothie"

# AI-powered demo
curl -X POST http://localhost:9090/api/v1/test/llmdemo
```

Without the API key, the regular search still works perfectly.

---

## How It Works

### Product Data

The raw product data has messy fields like `"$42.50/kg, MOQ 25 kg"`. The system parses these into proper numbers at load time:
- `pricePerKg` → 42.50
- `moqKg` → 25

This lets you filter by actual values, not text matching. The original text is kept for reference.

### Project Workflow

Projects have two states: **DRAFT** and **SUBMITTED**

Rules:
- You can only add/remove items to DRAFT projects
- You can't submit an empty project
- Only DRAFT projects can be deleted

### Search

All filters combine together. Keyword search looks across:
- Product name and listing
- Category and form
- Certifications and sourcing
- Notes and suggested use

---

## What I Built With

| Component | Technology |
|-----------|------------|
| Language | Java 21 |
| Framework | Spring Boot 3.4 |
| Database | SQLite (single file, no setup) |
| Documentation | Swagger/OpenAPI |
| AI Integration | Spring AI + OpenRouter |

---

## What I'd Improve With More Time

1. **Database migrations** — Use Flyway instead of auto-creating tables
2. **Vector search** — Add PostgreSQL with pgvector for true semantic search
3. **Authentication** — Add login so each user sees only their own projects
4. **Supplier portal** — Let suppliers manage their own product listings
5. **Notifications** — Send emails when projects are submitted
6. **More tests** — Add tests for edge cases like concurrent edits

---

## Trade-offs in Design Decisions

1. **SQLite vs. PostgreSQL/MySQL**: Selected SQLite to strictly adhere to the "no external dependencies/setup" requirement, optimizing for evaluator experience. The trade-off is reduced concurrent write throughput and loss of true vector search (pgvector) in favor of zero-friction setup.
2. **AI Search Strategy**: Initially attempted synchronous semantic search, but without a dedicated vector DB, I opted for an "LLM-as-a-Query-Interpreter" pattern. The LLM extracts structured filters from natural language, which are then passed to the database. This is highly accurate but slower than vector embeddings. To mitigate latency, I implemented CircuitBreaker and RateLimiter with fallback to keyword searches.
3. **Data Modeling (JSON vs. RDBMS)**: The seed data (`products.json`) has highly unstructured text fields (e.g., "$38.00/kg, MOQ 25 kg"). Instead of blindly ingesting strings, I built an `IngredientParser` to extract typed numeric values (`pricePerKg`, `moqKg`). This cost upfront setup time but enables robust numeric filtering APIs.
4. **Soft Deletes**: Projects use logical soft-deletes (`deleted = true`) rather than physical deletion to preserve audit history, though it requires tracking the `deleted` flag in every query.

---

## Edge Cases Considered & Handled

1. **Submission Rules**: Implemented a state machine guarding the `ProjectStatus` (`DRAFT` → `SUBMITTED`). The API rejects (HTTP 409) attempts to modify, submit, or delete a project already in the `SUBMITTED` state. It also rejects submitting an empty project.
2. **Idempotent Project Creation**: Added an `idempotencyKey` field to project creation. If a user quickly double-clicks the create button, the API intercepts the duplicate uniquely constrained key and returns the existing project safely without throwing 500 errors.
3. **LLM Downtime/Errors**: The AI search (`/api/v1/products/ai-search`) is wrapped in Resilience4j. If OpenRouter times out, fails, or no API key is provided, the circuit breaker defaults to a robust keyword-based OR-logic search pattern to guarantee the user isn't stranded.
4. **Data Ingestion Duplicates**: Repetitive server restarts or calls to `/demo` won't duplicate seed data. The `DataIngestionService` uses upsert logic based on the `itemId` to ensure zero data duplication.
5. **Concurrency & Optimistic Locking**: Added `@Version` to `SampleProject` entities. If two buyers manipulate the exact same draft project items milliseconds apart, one gets a graceful `ObjectOptimisticLockingFailureException` rather than silently corrupting the item quantities.
6. **Graceful Error Responses**: Handled all API errors through an `@RestControllerAdvice` returning RFC-7807 `ProblemDetail` formats, so frontend clients reliably parse exact error reasons (HTTP 400 for validation, 404 for missing items, 409 for state conflicts).

---

## Configuration

| Setting | Default | Description |
|---------|---------|-------------|
| `OPENROUTER_API_KEY` | none | For AI search features |
| `SPRING_DATASOURCE_URL` | `jdbc:sqlite:figai.db` | Database location |

The app runs fine without any configuration — just `mvn spring-boot:run`.
