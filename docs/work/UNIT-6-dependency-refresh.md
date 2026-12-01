# UNIT-6 dependency refresh

Stub. Expand on docs/work/TEMPLATE.md before starting. Independent of UNIT-1 to UNIT-5,
but schedule it between Daraja units, never inside one. Evidence: the drift table in
docs/work/STATE-2026-12.md (versions-maven-plugin 2.18.0 display goals, 2026-12-01).

## Goal

Move the locked stack from Spring Boot 4.1.0 to 4.2.0 and take the stable releases that
come with it, re-proving every Boot 4 law in CLAUDE.md against the new line rather than
assuming it still holds.

Upgrades worth doing (stable releases only; milestones and release candidates such as
hibernate-core 8.0.0.CR2, junit-jupiter 6.2.0-M1, assertj-core 4.0.0-M1 and Maven
4.0.0-rc-7 are excluded):

- spring-boot-starter-parent 4.1.0 -> 4.2.0 (pom.xml:10). Brings with it, via the Boot
  BOM: spring-boot-maven-plugin 4.1.0 -> 4.2.0, tools.jackson 3.1.4 -> 3.3.0,
  spring-test 7.0.8 -> 7.1.0, and whatever Flyway and PostgreSQL JDBC versions Boot
  4.2.0 manages.
- org.postgresql:postgresql 42.7.11 -> 42.7.15 (patch line; Boot-managed).
- flyway 12.4.0 -> 13.13.0 is a major jump: take only what Boot 4.2.0 manages; do not
  override the BOM.
- com.jayway.jsonpath:json-path 2.10.0 -> 3.0.0 is a major jump: take only what Boot
  4.2.0 manages.

Already current: testcontainers 2.0.5 (pom.xml:29), archunit 1.5.1 (pom.xml:31), Maven
wrapper 3.9.16 (.mvn/wrapper/maven-wrapper.properties:3), Boot-managed Maven plugins
("All plugins with a version specified are using the latest versions").

## Acceptance

[ ] A1. Parent bumped to the newest stable Boot 4.x; no other version overridden unless
    a law requires it, each override justified in the PR.
[ ] A2. Every LOCKED STACK law in CLAUDE.md re-verified on the new line: modular test
    starters still exist, AutoConfigureMockMvc package unchanged, Jackson 3 bean is
    still JsonMapper, TestRestTemplate status re-checked. CLAUDE.md updated where a fact
    changed, citing the evidence.
[ ] A3. ArchUnit still reads the produced class files (negative control: one scratch G4
    violation fails the build, then git restore).
[ ] A4. Drift re-run after the bump shows no stable update left on the Boot line.
[ ] GREEN. verify-local.ps1 prints VERIFY-LOCAL: GREEN; branch pushed; PR open.
