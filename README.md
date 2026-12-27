# IntelliStudy 2.0 — Production-Ready AI Learning Ecosystem 🧠🚀

**IntelliStudy** is a production-grade, AI-powered academic and professional learning platform built with **Java 21** and **Spring Boot 3.5**. It combines **Hybrid RAG (Qdrant Vector + MySQL Full-Text + Reciprocal Rank Fusion + GraphRAG)**, **Transactional Outbox ACID consistency**, and **Adaptive Learning Science** (Feynman Technique, SM-2 Spaced Repetition, Concept-Mastery Heat-Graphs) across two connected experiences: **Study Studio 2.0** and the **Classic Learning Hub**.

---

## ✨ Key Features

### 🌟 Study Studio 2.0 (`/studio.html`)
* **📚 Multi-Document Workspaces:** Organize study materials into isolated workspaces supporting **PDF, `.txt`, and `.md`** files with SHA-256 deduplication, `%PDF-` signature validation, and async Java 21 Virtual-Thread indexing.
* **💬 Multi-Turn SSE Streaming RAG Chatbot:** Real-time token-by-token streaming with persistent conversation memory (MySQL + Redis), Markdown rendering, and **clickable page-level citations** (`[File · Page X]`).
* **🧠 Feynman Socratic Tutor ("Teach the AI"):** Explain any concept in your own words; the AI evaluates accuracy (`0–100%`) against your verified documents, surfaces knowledge gaps, asks probing Socratic follow-up questions in a multi-turn thread, and auto-creates flashcards.
* **🔥 Live Concept-Mastery Heat-Graph:** Visualizes extracted Knowledge Graph concepts color-coded by your live mastery (`WEAK` / `LEARNING` / `MASTERED`) driven by Feynman sessions and flashcard reviews.
* **⚡ Cross-Document Synthesis & Contradiction Detector:** Analyzes multiple documents in a workspace simultaneously to uncover shared themes, cross-links, and conflicting claims.
* **🃏 SM-2 Spaced Repetition Flashcards:** Automatically generated from knowledge gaps and quiz mistakes, scheduled using the SuperMemo-2 algorithm (`Again / Good / Easy`).
* **🎙️ Dual-Voice Micro-Podcast:** Generates engaging 2-minute Bangla/English study briefing scripts from your documents with built-in browser **Play / Stop Audio** (`speechSynthesis`).

### 🎓 Classic Learning Hub (`/index.html`)
* **🧠 Intelligent PDF Chat (RAG):** Upload any PDF document and ask questions; the AI retrieves exact context and provides grounded, accurate answers with multi-turn follow-up support.
* **📝 AI Quiz Generator & Auto Grader:** Generate 5-question multiple-choice quizzes from a **topic**, **pasted text**, or an **uploaded PDF**, complete with instant scoring, history tracking, and cognitive mistake autopsy.
* **📄 Smart Summarization:** Transform long, dense walls of text or complex academic papers into crisp bullet points, executive conclusions, and key takeaways in seconds.
* **🇧🇩 English-Bangla Bridge:** High-fidelity, natural-sounding translation of English study material into fluent Bangla while preserving domain-specific terminology.
* **🔌 MCP-Style Intent Routing:** `McpAgentLayer` classifies user intent (`RAG_ASK`, `SUMMARIZE`, `QUIZ`, `TRANSLATE`) and routes requests automatically to the right tool.
* **📊 Knowledge Graph Visualization:** Interactive Cytoscape.js graph (`/graph.html`) visualizing entities, concepts, and semantic relationships persisted in MySQL.
* **💾 Conversation Memory:** Session- and user-scoped memory powered by **MySQL + Redis** for seamless multi-turn follow-up questions.

---

## 🛠️ Technology Stack

| Layer | Technology | Why this was chosen? |
| :--- | :--- | :--- |
| **Core** | **Java 21 + Spring Boot 3.5.11** | Virtual Threads, Records, Pattern Matching, AOP, Bean Validation |
| **Core LLM & Embeddings** | **Gemini 2.5 Flash + `gemini-embedding-001`** | Fast reasoning + high-precision semantic embeddings via `LlmGateway` |
| **Relational DB (ACID)** | **MySQL 8 + Flyway (`V1`–`V5`)** | Strict ACID persistence, versioned migrations (`ddl-auto=validate`), `FULLTEXT` search |
| **Vector DB** | **Qdrant (REST API)** | HNSW Cosine Vector Search with `workspace_id` metadata filtering |
| **Graph Engine** | **JGraphT + `MySqlGraphStore`** | Multi-word BFS context expansion with lazy auto-load across restarts |
| **Cache & Rate Limit** | **Redis + `@RateLimited` AOP** | Conversation cache, PDF cache, and per-user rate limiting |
| **Security** | **Spring Security + OAuth2 + JWT** | Google OAuth2, Gmail SMTP verification, SHA-256 Refresh Token Rotation + Reuse Detection |
| **Frontend** | **HTML5, CSS3, Vue 3 (CDN), Marked.js** | Unified Warm Cream theme (`css/global.css`) across Studio 2.0 & Classic Hub |
| **CI/CD & Observability** | **Docker Compose, Actuator/Micrometer, GitHub Actions** | Automated unit/MockMvc tests, LLM latency/call metrics, reproducible containers |

---

## 🏗️ Engineering Architecture & Design Patterns

IntelliStudy follows a **Clean Modular Architecture** built on **SOLID** principles and battle-tested patterns:

1. **Transactional Outbox Pattern (ACID + Vector Consistency):**
   Document metadata, page-indexed chunks, and `outbox_events` (`AggregateType`, `EventType`) are committed atomically in MySQL. `OutboxIndexingWorker` asynchronously embeds chunks into Qdrant and extracts batched Knowledge Graphs into MySQL.
2. **Hybrid RAG Pipeline (Qdrant + MySQL Full-Text + RRF + GraphRAG):**
   `HybridWorkspaceRetriever` combines semantic vector hits from Qdrant and keyword hits from MySQL `FULLTEXT` using **Reciprocal Rank Fusion (RRF)**, boosted by JGraphT BFS neighbors (`Depth = 2`), with automatic overview fallback for broad questions:
   $$FinalScore(c) = \sum_{r \in \{vector, fts\}} \frac{1}{60 + rank_r(c)} + GraphBoost(c)$$
3. **Strategy & Factory Pattern:**
   `DocumentParser` (`DocumentParserServiceImpl` with `%PDF-` magic-byte check, `PlainTextDocumentParser` for `.txt`/`.md`) orchestrated via `DocumentParserFactory`.
4. **Decorator Pattern:**
   `MeteredLlmGateway` (`@Primary`) wraps `GeminiLlmGateway` to record `intellistudy.llm.calls` and `intellistudy.llm.latency` metrics via Micrometer.
5. **DRY & Security Hardening:**
   `@Valid` Java `record` DTOs, `GlobalExceptionHandler`, `SecurityUtils`, `CryptoUtils`, `JsonCleaner`, `UserScopedHistoryRepository`, and SHA-256 Refresh Token Rotation with family revocation on token reuse.

---

## 🚀 Deployment Guide (Docker Compose)

1. **Clone the repository:**
   ```bash
   git clone https://github.com/naim79992/IntelliStudy.git
   cd IntelliStudy
   ```
2. **Configure environment:** Create a `.env` file in the project root:
   ```env
   DB_PASSWORD=your_mysql_password
   GEMINI_API_KEY=your_gemini_api_key
   GOOGLE_CLIENT_ID=your_google_oauth_client_id
   GOOGLE_CLIENT_SECRET=your_google_oauth_client_secret
   SMTP_USERNAME=your_gmail_address
   SMTP_PASSWORD=your_16_char_app_password
   SMTP_FROM=your_gmail_address
   ```
3. **Run the full stack (App + MySQL 8 + Qdrant + Redis):**
   ```bash
   docker-compose up --build -d
   ```
4. **Access IntelliStudy:**
   * **Login / Sign Up:** `http://localhost:8090/login.html`
   * **Study Studio 2.0:** `http://localhost:8090/studio.html`
   * **Classic Hub:** `http://localhost:8090/index.html`

---

## 🧪 Automated Testing & CI

Run unit and MockMvc controller tests locally:
```bash
./mvnw test -Dtest="!IntelliStudyApplicationTests"
```
GitHub Actions (`.github/workflows/ci.yml`) automatically runs the test suite and packages the application on every push and pull request.

---

## 🖼️ UI Gallery

<img width="1280" height="1280" alt="image" src="https://github.com/user-attachments/assets/d37cd2b6-3012-41ae-8db0-04efc760099f" />
<img width="1911" height="887" alt="03 Home" src="https://github.com/user-attachments/assets/c266cac5-d926-405c-81d5-a6b6b2025793" />
<img width="1906" height="892" alt="3 2 Home" src="https://github.com/user-attachments/assets/268406b2-d025-4d9a-84a9-b7909a17236c" />
<img width="1911" height="821" alt="3 3 Home" src="https://github.com/user-attachments/assets/75551229-ccaa-46a8-aae7-7f5a4f4429f4" />
<img width="1917" height="675" alt="3 4 Home" src="https://github.com/user-attachments/assets/3c68972b-bc69-4bd1-af64-2b0618e9c0cc" />
<img width="971" height="672" alt="3 5 Home(askQS)" src="https://github.com/user-attachments/assets/a2b7312b-d928-4d79-9ffc-322520285793" />
<img width="1917" height="825" alt="4  pdfChat" src="https://github.com/user-attachments/assets/d9f6922f-5a63-4e6c-8a1b-a6dfa60e4df7" />
<img width="1917" height="882" alt="4 2 pdfChat" src="https://github.com/user-attachments/assets/d0956b78-00b6-4a7f-9601-8a6fa7fadde4" />
<img width="1102" height="847" alt="4 3 pdf chat agent on" src="https://github.com/user-attachments/assets/d0e4a608-a54e-4037-9006-c02987c2a8ca" />
<img width="1132" height="727" alt="4 4 pdfChat" src="https://github.com/user-attachments/assets/9fe515d0-86b5-4f47-b3de-0fcffe15b800" />
<img width="1122" height="807" alt="4 5 pdfchat(summarizepdf)" src="https://github.com/user-attachments/assets/3b133bf0-ba57-4c5a-ac9a-65e47b648ef4" />
<img width="1437" height="576" alt="4 5 dfchat knowledge graph" src="https://github.com/user-attachments/assets/0638de8c-1e15-4429-a02c-c4ee563397bb" />
<img width="1906" height="900" alt="5  Summarize" src="https://github.com/user-attachments/assets/70d9405a-1384-4d9d-a8cb-b22e2d29cdee" />
<img width="737" height="850" alt="5 2 summarize" src="https://github.com/user-attachments/assets/c5e1250e-a860-4971-a3a4-0d547f6a564e" />
<img width="1917" height="907" alt="6  Translate" src="https://github.com/user-attachments/assets/61f32b22-8bc2-4e1e-8837-b6bf490b0a45" />
<img width="1140" height="786" alt="6 2 translate" src="https://github.com/user-attachments/assets/78fc7f9f-10b1-4a55-84dd-ee6e3ae76a1e" />
<img width="1917" height="897" alt="7  Quiz" src="https://github.com/user-attachments/assets/4fd6fede-0ad8-466e-a1ad-f2acb998695d" />
<img width="1031" height="802" alt="7 2 QuizbyTopic" src="https://github.com/user-attachments/assets/56092dbd-4d2c-4621-8f71-60d34c184701" />
<img width="442" height="826" alt="7 2 2 Quizbytopic" src="https://github.com/user-attachments/assets/d3101aa4-6cee-47b4-b148-809798b3606a" />
<img width="472" height="695" alt="7 2 3 QuizByTopic" src="https://github.com/user-attachments/assets/bda3c0e7-1528-460f-bc17-b8fedf1ecf7f" />
<img width="992" height="870" alt="7 3 QuizFromText" src="https://github.com/user-attachments/assets/5d81691b-1e29-4ec5-bcbc-56c8921028ae" />
<img width="952" height="777" alt="7 3 2 QuizFromText" src="https://github.com/user-attachments/assets/e451aeed-2aa1-40d8-99b1-184183be044d" />
<img width="912" height="712" alt="7 3 3 Quizfrompdf" src="https://github.com/user-attachments/assets/7ffe7582-732c-4fd0-b79b-a029878c2814" />

---
*Architected for Intelligence. Built for Learning.* 🎓  
**Developed by Naim.**
