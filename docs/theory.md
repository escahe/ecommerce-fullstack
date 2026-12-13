# Theory questions

## 1. How I would implement the Repository pattern in this project

The Repository pattern puts a collection-like interface between the business logic and the way data is stored. The service asks "give me the product with this id" or "save this order" and does not know whether there is SQL, JPA or a test double behind it.

In this project each module is a hexagon, so the repository is an **outbound port**:

```java
// catalog/application/port/out/ProductRepository.java: plain Java, no Spring Data
public interface ProductRepository {
    Product save(Product product);
    Optional<Product> findById(Long id);
    PageResult<Product> search(ProductSearchCriteria criteria, PageQuery page, ProductSort sort);
    boolean decrementStock(Long productId, int quantity);   // false: not enough stock
}
```

(Shortened: the real interface has a few more methods.)

- **The port** lives in `application/port/out` and speaks the language of the domain: `decrementStock`, `search(filter, page)`. It returns domain objects and its own small `PageResult`, never Spring Data types.
- **The adapter** lives in `adapter/out/persistence`. It implements the port by delegating to a Spring Data `JpaRepository`, which gives the basic CRUD for free, and adds what the domain needs: JPA Specifications for the catalog search, an entity graph to load an order with its items in one query, and the atomic `UPDATE ... WHERE stock >= :quantity` for stock.
- **The services** (`ProductService`, `StockReservationService`) depend only on the port. Unit tests mock the port, and integration tests run the adapter against a real PostgreSQL with Testcontainers.
- **ArchUnit tests** keep it that way: Spring Data repositories may only live in `adapter/out/persistence`, and `application` cannot depend on `adapter`. If someone injects a `JpaRepository` into a service, the build fails.

Why not inject the Spring Data repository straight into the service, which is the usual Spring shortcut? For a small CRUD app that is fine. Here it would leak persistence details into the business logic: query methods named after columns, `Specification` objects built inside services, and tests that need a database for logic that has nothing to do with SQL. The port also documents exactly which queries the module needs, which is the list I would look at first when tuning indexes or moving a module to its own database.

One rule I kept: one repository per aggregate root. `Order` has a repository and `OrderItem` does not, because items are saved and loaded through their order (cascade and `orphanRemoval`).

## 2. JPA vs Hibernate, and when I would use each

**JPA** (Jakarta Persistence) is a specification: a set of interfaces and annotations (`@Entity`, `@OneToMany`, `EntityManager`, JPQL, the Criteria API) that describe how Java objects map to relational tables. It has no implementation of its own.

**Hibernate** is an implementation of JPA (the most used one, and the default in Spring Boot). It does the real work: generates the SQL, manages the persistence context, dirty checking and lazy loading. It also has features that go beyond the specification.

| | JPA | Hibernate |
|---|---|---|
| What it is | Specification (API) | Implementation (ORM) plus its own extra API |
| Portability | Code works with any provider (Hibernate, EclipseLink) | Hibernate-specific features tie the code to Hibernate |
| Examples | `@Entity`, `@Inheritance`, `@Version`, `EntityManager`, JPQL, Criteria | Batch fetching, `@BatchSize`, statistics, natural ids, filters, second-level cache integrations, its own types |

When I use each:
- **JPA by default.** Entities, relationships, inheritance and queries use the standard annotations and JPQL, so the code reads the same to anyone who knows JPA and the provider could change. In this project: `@Inheritance(strategy = SINGLE_TABLE)` for `User`, `@Version` on `Product`, `@ManyToOne` and `@OneToMany` for orders, JPA Specifications (built on the Criteria API) for the catalog search.
- **Hibernate when the specification does not cover the need**, mostly for performance and diagnostics, and preferably through configuration rather than annotations in the domain. Here: `hibernate.default_batch_fetch_size` to load lazy relationships in batches (avoids N+1), JDBC batching for inserts, and Hibernate statistics in the tests that count SQL statements.
- **Neither, for a few statements.** When one SQL statement is clearer and safer than loading entities, I write a JPQL bulk update. The stock decrement is one: a conditional `UPDATE` that cannot oversell, instead of read, check and write.

In practice, with Spring Data JPA most code talks to the JPA API through Spring Data, and Hibernate is the engine underneath. Knowing Hibernate still matters, because it explains the behaviour you see in production: when a lazy collection triggers a query, why `open-in-view` is dangerous, what a flush does.

## 3. Advantages of React compared to other frontend frameworks

- **Components are just functions of state.** The UI is a function of props and state, and hooks (`useState`, `useEffect`, custom hooks) reuse behaviour without inheritance. In this project the cart, the catalog filters and the checkout logic are hooks and small components that are easy to test in isolation.
- **It is a library, not a full framework.** React only renders. Routing, state, forms and data fetching are separate choices, so each part can be the best fit: React Router, Redux Toolkit with RTK Query, React Hook Form with Zod, Material UI. Angular gives one opinionated answer for everything, which helps consistency in big teams but is heavier to start with and to change.
- **Ecosystem and community.** The largest ecosystem of libraries, component kits and answers. Almost any problem (forms, accessibility, tables, testing) has a mature, maintained solution.
- **TypeScript and JSX.** JSX is JavaScript, so typing, refactoring and autocompletion work across templates and logic. Vue and Angular templates need their own tooling for the same.
- **Testing.** React Testing Library tests the screen the way a user uses it (find the button by its label, click, expect the text), not implementation details. Together with MSW to mock the network, the frontend tests here render the real routes against fake API responses.
- **Safe by default against XSS.** React escapes everything it renders; injecting raw HTML needs an explicit `dangerouslySetInnerHTML`, which an ESLint rule forbids in this project.
- **Hiring and longevity.** It is the most widely used frontend library, backed by Meta and a large community, so it is easy to find people who know it and libraries that support it.

Trade-offs to be fair: because React leaves so many choices open, a team needs conventions or each project ends up different; and performance tuning (memoization, avoiding re-renders) is more manual than with Svelte or Vue's fine-grained reactivity. Angular can be a better fit for a large enterprise team that wants one structure imposed for everyone.

## 4. How I would organize my time over 2 days

My approach: plan first, build the backend in vertical slices with its tests, then the frontend on top of a finished API, and keep the last hours for packaging and documentation. Every feature goes on its own branch with its own pull request and CI, so `main` always works and an unfinished feature never blocks delivery.

This is the plan I followed for this project (times from the commit history):

**Day 1: plan and backend foundations**
- Morning (≈ 1 h): read the brief, write the plan with the requirements checklist, the architecture, the domain model and the order of the branches. Decide early what is out of scope (refresh tokens, admin UI) so it does not eat time later.
- Morning to afternoon: project setup with everything that is expensive to add later: error handling, validation, ArchUnit rules, Testcontainers, the coverage gate and CI. Then the data model (entities, Flyway migrations, inheritance, demo data) with its persistence tests.
- Evening: authentication with JWT, roles and rate limiting, with the security tests.

**Day 2: business features, frontend, packaging**
- Early morning: products (CRUD and search) and orders (stock, idempotency, history). The backend is complete here, with coverage checked above 80 %.
- Late morning to afternoon: frontend setup (routing, store, API layer, login and registration), then the catalog with filters, then the cart, checkout and order history, with tests for each.
- Afternoon: Docker Compose for the whole stack, smoke tests and load tests.
- Evening: README, this document, screenshots.

**Delivery morning**: final review of the whole flow from a clean clone, no new features.

What made it work:
- **Most important first.** The brief weights backend and frontend equally, so both had to be complete before any extra. Extras (Docker, Swagger, frontend tests, responsive design) were planned but built only after the core.
- **Tests with each feature, not at the end.** The 80 % coverage is a gate in CI from the first branch, so there was never a "write tests" phase to rush.
- **Small, reviewable steps.** One branch per feature, reviewed and merged before the next one. When something went wrong (a CORS error behind nginx in the Docker branch), it was found and fixed in the branch that caused it.
- **A conscious cut list.** The optional admin page for products was not built; product management is shown through Swagger UI and listed under "what would come next" in the README.
