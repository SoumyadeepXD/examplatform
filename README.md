# Coding Exam Platform

Self-hosted LAN coding exam platform built in phases with Spring Boot, PostgreSQL, JavaFX, and Docker-based judging.

## Phase 1

This phase creates the Maven multi-module skeleton and database foundation:

- `common`: shared DTOs and enums
- `server`: Spring Boot API server with Flyway-backed PostgreSQL schema
- `client`: JavaFX shell application
- `compose.yaml`: local PostgreSQL 16 service

## Local Setup

Copy the sample environment file if you want to customize defaults:

```sh
cp .env.example .env
```

Start PostgreSQL:

```sh
docker compose up -d postgres
```

Build all modules:

```sh
./mvnw clean verify
```

Run the server:

```sh
./mvnw -pl server spring-boot:run
```

Check the server:

```sh
curl http://localhost:8080/api/status
```
