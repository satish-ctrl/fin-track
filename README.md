# FinTrack — Personal Finance Management System (Backend)

A personal finance management platform built with Spring Boot and PostgreSQL, with secure JWT authentication and AI-powered finance features.

![Java](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![Spring Security](https://img.shields.io/badge/Spring_Security-6DB33F?style=for-the-badge&logo=springsecurity&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-316192?style=for-the-badge&logo=postgresql&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-C71A36?style=for-the-badge&logo=apachemaven&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=for-the-badge&logo=docker&logoColor=white)

## Overview

FinTrack helps a user keep track of their money in one place. After signing up, a user can add accounts, organise spending into categories and record income and expense transactions. A dashboard summarises balances and recent activity, and a set of AI modules gives insights, answers finance questions, suggests categories, predicts expenses and flags unusual transactions. Every user's data is kept separate, so each person only ever sees their own accounts and transactions.

## Features

- User registration and login with Spring Security and JWT authentication
- Email verification and forgot/reset password flow using an email (SMTP) service
- Account management — create, list, update and delete accounts, with per-account balance tracking
- Category management — create, list, update and delete income/expense categories
- Transaction management — record, list, update and delete transactions, with filters by account, category, type, date range and keyword search, plus pagination
- Dashboard summary — total balance, income and expense totals, recent transactions and category-wise summaries
- Data export — download transactions as CSV, Excel (.xlsx) and PDF
- User-specific data access, so users can only access their own data
- AI modules (Spring AI with the OpenAI API):
  - Financial Insights
  - Finance Chatbot
  - Smart Expense Categorization
  - Expense Prediction
  - Anomaly Detection
- Database migrations with Flyway
- Actuator health endpoint exposed for deployment checks
- Dockerfile included for containerised deployment

## Tech Stack

- **Language:** Java 21
- **Framework:** Spring Boot 4.1.1 (Spring Web MVC, Spring Data JPA, Spring Security, Spring Mail, Spring AI 2.0.2 with OpenAI)
- **Database:** PostgreSQL, with Flyway migrations
- **Authentication:** JWT (jjwt)
- **Export libraries:** Apache POI (Excel), OpenPDF (PDF)
- **Build tool:** Maven (wrapper included)
- **Other:** Lombok, Docker

## Project Structure

```text
src/main/java/com/fintrack/
├── config/       # Security, CORS, OpenAPI and AI configuration
├── controller/   # REST controllers (auth, account, category, transaction, dashboard, export, AI)
├── dto/          # Request and response DTOs
├── entity/       # JPA entities (User, Account, Category, Transaction)
├── exception/    # Custom exceptions and the global exception handler
├── repository/   # Spring Data JPA repositories
├── security/     # JWT filter and user details service
├── service/      # Business logic, including the AI services
└── util/         # JWT utility
src/main/resources/
├── application.properties
└── db/migration/ # Flyway SQL migrations
```

## Getting Started

### Prerequisites

- Java 21
- PostgreSQL
- Maven (or use the included Maven wrapper)

### Clone the repository

```bash
git clone https://github.com/satish-ctrl/fin-track.git
cd fin-track
```

### Configuration

The application reads its configuration from environment variables (see `src/main/resources/application.properties`). Set the following before running:

```text
DB_URL=jdbc:postgresql://localhost:5432/<your-database>
DB_USERNAME=<your-database-username>
DB_PASSWORD=<your-database-password>
JWT_SECRET=<a-long-random-secret>
MAIL_USERNAME=<your-mail-username>
MAIL_PASSWORD=<your-mail-password>
FRONTEND_URL=<your-frontend-url>
OPENAI_API_KEY=<your-openai-api-key>
```

Optional variables include `PORT`, `JWT_EXPIRATION`, `OPENAI_MODEL`, `FLYWAY_ENABLED`, `FLYWAY_BASELINE_ON_MIGRATE` and `FLYWAY_VALIDATE_ON_MIGRATE`.

### Run the application

```bash
./mvnw spring-boot:run
```

On Windows, use `mvnw.cmd spring-boot:run`.

## API Endpoints

### Authentication (`/api/auth`)

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/api/auth/register` | Register a new user |
| POST | `/api/auth/login` | Log in and receive a JWT |
| GET | `/api/auth/verify-email` | Verify a user's email |
| POST | `/api/auth/resend-verification` | Resend the verification email |
| POST | `/api/auth/forgot-password` | Request a password reset email |
| POST | `/api/auth/reset-password` | Reset the password |

### Accounts (`/api/accounts`)

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/api/accounts` | Create an account |
| GET | `/api/accounts` | List the user's accounts |
| GET | `/api/accounts/{id}` | Get an account by id |
| PUT | `/api/accounts/{id}` | Update an account |
| DELETE | `/api/accounts/{id}` | Delete an account |

### Categories (`/api/categories`)

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/api/categories` | Create a category |
| GET | `/api/categories` | List the user's categories |
| PUT | `/api/categories/{id}` | Update a category |
| DELETE | `/api/categories/{id}` | Delete a category |

### Transactions (`/api/transactions`)

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/api/transactions` | Create a transaction |
| GET | `/api/transactions` | List transactions (supports filters and pagination) |
| GET | `/api/transactions/{id}` | Get a transaction by id |
| PUT | `/api/transactions/{id}` | Update a transaction |
| DELETE | `/api/transactions/{id}` | Delete a transaction |

### Dashboard and Export

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/api/dashboard/summary` | Dashboard summary for the logged-in user |
| GET | `/api/export/csv` | Export transactions as CSV |
| GET | `/api/export/excel` | Export transactions as Excel |
| GET | `/api/export/pdf` | Export transactions as PDF |

### AI Features (`/api/ai`)

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/api/ai/insights` | Financial insights |
| POST | `/api/ai/chat` | Finance chatbot |
| POST | `/api/ai/categorize` | Smart expense categorization |
| GET | `/api/ai/predict-expenses` | Expense prediction |
| GET | `/api/ai/anomalies` | Anomaly detection |

## Related Repository

- Frontend: [fin-track-frontend](https://github.com/satish-ctrl/fin-track-frontend)

## Author

**Satish Chand**

- GitHub: https://github.com/satish-ctrl
- LinkedIn: https://www.linkedin.com/in/satish-chand250
- Email: satishchand3536@gmail.com
