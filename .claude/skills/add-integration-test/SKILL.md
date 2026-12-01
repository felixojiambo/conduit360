---
name: add-integration-test
description: Add a conduit360 integration test - extend AbstractPostgresIT, MockMvc for web assertions, never TestRestTemplate, drive services directly instead of relying on ApplicationReadyEvent.
---

# add-integration-test

## When to use

Any behavior that needs the Spring context, Postgres or the web layer. Pure logic in
`common` or `daraja` gets a plain JUnit `*Test` instead (see `LogSanitizerTest`).

## Steps

1. Name the class `<Subject>IT` under `app/src/test/java/com/conduit360/app/...`.
   Failsafe runs `*IT`; surefire runs `*Test`.
2. Annotate `@SpringBootTest` and extend `com.conduit360.testing.AbstractPostgresIT`. It
   wires the singleton Testcontainers Postgres through `@DynamicPropertySource`. Never
   start or stop containers yourself; Ryuk reaps them.
3. For web assertions add `@AutoConfigureMockMvc` imported from
   `org.springframework.boot.webmvc.test.autoconfigure` and inject `MockMvc`.
4. Never use `TestRestTemplate`. For non-enum HTTP methods use
   `MockMvcRequestBuilders.request(String, URI)`.
5. Do not assert on `ApplicationReadyEvent` side effects. Drive the service directly and
   assert the round trip.
6. Run `.\mvnw.cmd clean verify` and read the reactor summary from the bottom.

## Files touched

- `app/src/test/java/com/conduit360/app/<feature>/<Subject>IT.java`
- `app/pom.xml` only if a new modular test starter is needed (never
  `spring-boot-starter-test`)

## Gates that apply

- G3 `ArchitectureLawsTest.g3NoTestRestTemplate`: no class in any module's test code
  depends on a type named `TestRestTemplate`.
- G7 `scripts/verify-gates.ps1`: no pom declares `spring-boot-starter-test`.
- The ApplicationReadyEvent rule is prose only.

## Example from this codebase

`app/src/test/java/com/conduit360/app/web/WebLayerIT.java`:

```java
@SpringBootTest
@AutoConfigureMockMvc
class WebLayerIT extends AbstractPostgresIT {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void unknownPathYieldsProblemDetail() throws Exception {
        mockMvc.perform(get("/internal/does-not-exist"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.requestId").exists());
    }
}
```
