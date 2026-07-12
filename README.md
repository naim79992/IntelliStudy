# IntelliStudy — Advanced AI-Powered Learning Ecosystem 🧠🚀

**IntelliStudy** is a state-of-the-art **Contextual Enrichment Framework (CEF)** designed for academic and professional document interaction. Built with **Java 21** and **Spring Boot 3.5**, it integrates **Graph-Augmented RAG (Retrieval-Augmented Generation)** to provide deep semantic insights, automated assessments, and linguistic bridging.

---

## ✨ Key Features

*   **🧠 Intelligent PDF Chat (RAG):** Upload any document and ask questions; the AI finds the exact context using a hybrid of vector search and graph-based semantic traversal to provide precise, grounded answers.
*   **📝 AI Quiz Generator:** Generate multiple-choice quizzes from a specific **topic**, **pasted text**, or an **uploaded PDF**. It includes an **Auto Grader** for instant performance evaluation and semantic feedback.
*   **📄 Smart Summarization:** Transform long, dense walls of text or complex academic papers into crisp, clear bullet points and key insights in seconds.
*   **🇧🇩 English-Bangla Bridge:** High-fidelity, natural-sounding translation for English text into Bangla while maintaining domain-specific terminology.
*   **🔌 Model Context Protocol (MCP) Tools:** Seamlessly integrates specialized tools like the **Document Reader**, **Semantic Search**, and **Quiz Builder** for a unified AI experience.
*   **📊 Knowledge Graph Visualization:** Ability to visualize semantic relationships and entity links within your documents as a knowledge graph.
*   **💾 Conversation Memory:** Session-based memory (powered by MySQL) allows the AI to remember previous interactions for multi-turn follow-up questions.

---

## 🛠️ Technology Stack

The technical architecture is mission-driven, prioritizing high-precision retrieval and secure scalability:

| Technology | Implementation | Why this was chosen? |
| :--- | :--- | :--- |
| **Java 21** | Backend Core | Modern syntax, Pattern Matching, and Virtual Threads for high throughput. |
| **Spring Boot 3.5** | Framework | Industry-standard for robust, maintainable micro-services. |
| **Gemini 2.5 Flash** | Core LLM Engine | Superior speed-to-intelligence ratio and massive context window. |
| **DuckDB** | Vector DB | Blazingly fast local analytical vector search (768d). |
| **Redis** | Metadata Cache | Caches RAG contexts and session history to eliminate repetitive AI calls. |
| **JGraphT** | Semantic Graph | Enables BFS-based context expansion to solve "lost-in-the-middle" problems. |
| **MySQL** | Persistence | Stores session memory and hashed refresh identifiers. |
| **JWT + Rotation** | Security | Ensures statelessness with high security via DB-backed token rotation. |
| **Docker** | Orchestration | Guarantees "Works on My Machine" parity across all environments. |

---

## 🏗️ Engineering Architecture

IntelliStudy implements a **Clean Layered Architecture** powered by the proprietary **CEF** engine:

### 1. MCP Routing Layer
The `McpAgentLayer` acts as the "Brain" of the system. It uses **Intent Classification** via Gemini 2.5 Flash to route queries to specialized tools like `RAG_ASK`, `SUMMARIZE`, or `QUIZ` based on user input.

### 2. Hybrid RAG Pipeline (Graph + Vector)
IntelliStudy uses a multi-layered retrieval strategy:
*   **Vector Search:** Text is split into chunks (1000 chars, 200 overlap) and embedded via `text-embedding-004` into DuckDB.
*   **GraphRAG:** Maps semantic relationships between entities using JGraphT.
*   **Graph-Boosted Scoring:** During retrieval, if a chunk contains a neighbor node (BFS Depth=2) of the query concept, it receives a **+0.15 score boost**.

$$FinalScore = VectorRankScore + \sum(GraphMatchBoost)$$

---

## 🚀 Deployment Guide (Dockerized)

1.  **Clone the repository:**
    ```bash
    git clone https://github.com/naim79992/IntelliStudy.git
    cd IntelliStudy
    ```
2.  **Configure environment:** Create a `.env` file and add your `GEMINI_API_KEY`.
3.  **Run the stack:**
    ```bash
    docker-compose up --build -d
    ```
4.  **Access the dashboard:** Open your browser and go to `http://localhost:8080`.

---

## 🖼️ UI Gallery

The system features a modern, intuitive interface for all study tools:
*   **Secure Authentication:** Google OAuth2 and email-based login.
*   **Centralized Hub:** A home for all 5+ AI tools and real-time MCP tool status.
*   **Contextual Chat:** A robust PDF interaction interface with "Librarian Agent" activation.
*   **Dynamic Assessment:** Interactive quiz interface with color-coded grading and performance summaries.

<img width="1280" height="1280" alt="image" src="https://github.com/user-attachments/assets/d37cd2b6-3012-41ae-8db0-04efc760099f" />
<img width="1911" height="887" alt="03 Home" src="https://github.com/user-attachments/assets/c266cac5-d926-405c-81d5-d9a50ca28648" />
<img width="1906" height="892" alt="3 2 Home" src="https://github.com/user-attachments/assets/268406b2-d025-4d9a-84a9-b7909a17236c" />
<img width="1911" height="821" alt="3 3 Home" src="https://github.com/user-attachments/assets/75551229-ccaa-46a8-aae7-7f5a4f4429f4" />
<img width="1917" height="675" alt="3 4 Home" src="https://github.com/user-attachments/assets/3c68972b-bc69-4bd1-af64-2b0618e9c0cc" />
<img width="971" height="672" alt="3 5 Home(askQS)" src="https://github.com/user-attachments/assets/a2b73120-d21c-47d9-9ffc-322520285793" />
<img width="1917" height="825" alt="4  pdfChat" src="https://github.com/user-attachments/assets/d9f6922f-5a63-4e6c-8a1b-a6dfa60e4df7" />
<img width="1917" height="882" alt="4 2 pdfChat" src="https://github.com/user-attachments/assets/d0956b78-00b6-4a7f-9601-8a6fa7fadde4" />
<img width="1102" height="847" alt="4 3 pdf chat agent on" src="https://github.com/user-attachments/assets/d0e4a608-a54e-4037-9006-c02676c2a8ca" />
<img width="1132" height="727" alt="4 4 pdfChat" src="https://github.com/user-attachments/assets/9fe515d0-86b5-4547-b3de-0fcffe15b800" />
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
