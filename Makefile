.PHONY: up down logs ps backend backend-postgres backend-neon frontend test build clean

## Bring up local infrastructure (Postgres, Kafka, Redis)
up:
	docker compose up -d

## Stop infrastructure and remove volumes
down:
	docker compose down -v

logs:
	docker compose logs -f

ps:
	docker compose ps

## Run the Spring Boot API with the in-memory H2 dev profile (no Docker required)
backend:
	cd backend && mvn -q -pl segara-app -am -DskipTests package
	java -jar backend/segara-app/target/segara-app-0.1.0-SNAPSHOT.jar

## Run the Spring Boot API against local Postgres (requires `make up` first)
backend-postgres:
	cd backend && mvn -q -pl segara-app -am -DskipTests package
	java -jar backend/segara-app/target/segara-app-0.1.0-SNAPSHOT.jar --spring.profiles.active=postgres

## Run the Spring Boot API against the managed Neon Postgres (reads ./.env).
## Flyway applies pending migrations on startup.
backend-neon:
	cd backend && mvn -q -pl segara-app -am -DskipTests package
	set -a && . ./.env && set +a && java -jar backend/segara-app/target/segara-app-0.1.0-SNAPSHOT.jar --spring.profiles.active=postgres

## Run the SolidJS dev server
frontend:
	cd frontend && npm install && npm run dev

## Run all tests and build checks
test:
	cd backend && mvn verify
	cd frontend && npm install && npm run build

## Package without tests
build:
	cd backend && mvn -DskipTests package
	cd frontend && npm install && npm run build

clean:
	cd backend && mvn clean
	rm -rf frontend/node_modules frontend/dist
