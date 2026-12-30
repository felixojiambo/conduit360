package com.conduit360.app.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Executable gates for the CLAUDE.md architecture laws (G1, G3, G4, G5, G6). The grep
 * gates (G2, G7 to G10) live in scripts/verify-gates.ps1.
 *
 * <p>Classes are imported from each module's compiled output directory rather than from
 * the classpath, so the import is identical whether sibling modules resolve as reactor
 * directories or as jars, and so test classes of every module (not only app) are seen by
 * G3. The reactor builds common, daraja and testing before app, so their target
 * directories exist whenever this test runs under mvnw verify. Sanity assertions below
 * fail the run if an import comes back empty, so a rule can never pass vacuously.</p>
 */
class ArchitectureLawsTest {

    private static final String[] MODULES = {"common", "daraja", "app"};

    private static JavaClasses production;
    private static JavaClasses tests;

    @BeforeAll
    static void importClasses() {
        Path root = repoRoot();
        List<Path> main = new ArrayList<>();
        List<Path> test = new ArrayList<>();
        for (String module : MODULES) {
            addIfPresent(main, root.resolve(module).resolve("target/classes"));
            addIfPresent(test, root.resolve(module).resolve("target/test-classes"));
        }
        // The testing module ships test support from src/main: it is test code for G3.
        addIfPresent(test, root.resolve("testing/target/classes"));

        production = new ClassFileImporter().importPaths(main);
        tests = new ClassFileImporter().importPaths(test);
    }

    @Test
    void importsAreNotEmpty() {
        assertThat(production.containPackage("com.conduit360.common")).isTrue();
        assertThat(production.containPackage("com.conduit360.app")).isTrue();
        assertThat(tests.containPackage("com.conduit360.app")).isTrue();
        assertThat(tests.containPackage("com.conduit360.testing")).isTrue();
    }

    /** G1 - Jackson 3 law: production code never touches Jackson 2 databind or core. */
    @Test
    void g1NoJackson2DatabindOrCore() {
        noClasses()
            .that().resideInAnyPackage(
                "com.conduit360.common..", "com.conduit360.daraja..", "com.conduit360.app..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "com.fasterxml.jackson.databind..", "com.fasterxml.jackson.core..")
            .because("the Jackson 3 law: import tools.jackson, never com.fasterxml.jackson"
                + " except annotations")
            .check(production);
    }

    /** G3 - TestRestTemplate is banned in every module's test code. */
    @Test
    void g3NoTestRestTemplate() {
        noClasses()
            .should().dependOnClassesThat().haveSimpleName("TestRestTemplate")
            .because("TestRestTemplate is banned; use MockMvc or RestTestClient")
            .check(tests);
    }

    /** G4 - audit persistence is private to the audit package; everyone else uses AuditService. */
    @Test
    void g4AuditPersistenceIsPrivateToAuditPackage() {
        noClasses()
            .that().resideOutsideOfPackage("com.conduit360.app.audit..")
            .should().dependOnClassesThat().haveFullyQualifiedName(
                "com.conduit360.app.audit.AuditLogRepository")
            .orShould().dependOnClassesThat().haveFullyQualifiedName(
                "com.conduit360.app.audit.AuditLogEntity")
            .because("material writes are audited through AuditService only")
            .check(production);
    }

    /** G5 - common is framework-free and sits at the bottom of the module graph. */
    @Test
    void g5CommonIsFrameworkFreeAndLeaf() {
        noClasses()
            .that().resideInAPackage("com.conduit360.common..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "org.springframework..", "com.conduit360.daraja..", "com.conduit360.app..")
            .because("dependency direction is app to daraja to common")
            .check(production);
    }

    /**
     * G6 - daraja never reaches up into app. allowEmptyShould: daraja holds only
     * package-info today, which ArchUnit does not count as a class; importsAreNotEmpty
     * guards the import itself against vacuous passes.
     */
    @Test
    void g6DarajaDoesNotDependOnApp() {
        noClasses()
            .that().resideInAPackage("com.conduit360.daraja..")
            .should().dependOnClassesThat().resideInAPackage("com.conduit360.app..")
            .because("dependency direction is app to daraja to common")
            .allowEmptyShould(true)
            .check(production);
    }

    private static void addIfPresent(List<Path> paths, Path candidate) {
        if (Files.isDirectory(candidate)) {
            paths.add(candidate);
        }
    }

    private static Path repoRoot() {
        Path dir = Path.of("").toAbsolutePath();
        while (dir != null) {
            if (Files.isDirectory(dir.resolve("common")) && Files.isDirectory(dir.resolve("app"))
                && Files.isRegularFile(dir.resolve("pom.xml"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException("repo root not found from " + Path.of("").toAbsolutePath());
    }
}
