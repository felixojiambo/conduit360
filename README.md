# conduit360

conduit360 is a payment aggregation platform. It collects customer payments through the
platform shortcode and settles funds onward to each merchant's registered destination.
Merchants integrate against the conduit360 API; the platform handles collection,
ledgering, settlement and reconciliation.

## Run it

Prerequisites: JDK 25, Docker Desktop.

    docker compose -f docker-compose.local.yml up -d
    .\mvnw.cmd -q install -DskipTests
    .\mvnw.cmd -pl app spring-boot:run "-Dspring-boot.run.profiles=local"

Health check: http://localhost:8091/actuator/health

