## MemoryChat – AI Powered Context Aware Chat Application with Semantic Conversation Search 
MemoryChat is an AI-powered Android chat application that enhances traditional messaging with intelligent, context-aware conversation retrieval. Instead of keyword search, it uses semantic search to understand the meaning of conversations, so users can ask a question such as *"where is the meeting?"* and receive a meaningful answer along with the matching messages.
 
---
 
### Problem Statement
Traditional chat applications rely only on keyword-based search. Users must remember the exact words used in a message, and results are poor when messages have typing errors, abbreviations or different wording. Long conversations also contain important meetings, deadlines and decisions that are hard to find or summarise manually.
MemoryChat provides a single, simple mobile messaging application that understands the meaning of conversations, lets users retrieve information with natural language questions, summarises chats and organises them automatically.
 
---
 
### Key Features
- **Semantic Conversation Search (main feature):** Retrieve messages by meaning using Gemini Embeddings and Pinecone, with a semantic match score for each result.
- **AI Answer:** Natural language answer generated from the retrieved messages.
- **Sync Existing Messages:** Indexes older messages so they can be searched.
- **Chat Summarization:** Structured summary with main discussion, decisions, tasks and deadlines, and important dates and times, with Copy, Share and History options.
- **Automatic Categorization:** Assigns a category with confidence percentage and reason, and saves it for the conversation.
- **Category History:** Seven category cards (Education, Work, Personal, Plans & Meetings, Tasks & Reminders, Finance, Travel) showing the number of conversations in each.
- **Smart Reminder Extraction:** Extracts upcoming dates and tasks from conversations.
- **Secure Real-time Messaging:** Firebase login, real-time messaging and media sharing.
- **User-friendly Interface:** Simple home screen, card-style layout and clear buttons.
- **Scalability:** New AI features can be added to the backend without changing the existing app design.
 
---
 
### System Architecture
```
User ──► Android App (Java + XML)
              │
              ├──► Firebase (Authentication / Realtime Database / Storage)
              │
              └──► Node.js Backend (REST over HTTPS)
                        │
                        ├──► Google Gemini  (embeddings, answers, summaries, categories)
                        └──► Pinecone       (vector database, similarity search)
```
**Data flow:** Messages are stored in the Firebase Realtime Database. For semantic search, the Node.js backend creates an embedding of the message or query using Gemini and stores or searches it in Pinecone. The most similar messages are returned to Gemini, which generates the final answer, summary or category, and the result is displayed in the app.
 
---
 
### Tech Stack
| Layer | Technology |
|---|---|
| Mobile App | Android Studio, Java, XML (minimum API 21) |
| Authentication, Database, Storage | Firebase Authentication, Realtime Database, Storage |
| Backend | Node.js (JavaScript) REST API |
| AI / Embeddings | Google Gemini Embeddings and Gemini generative model |
| Vector Database | Pinecone |
| Build Tool | Gradle |
| Testing Tools | Android Emulator (AVD), physical Android device, Logcat (`HOME_DEBUG`), Firebase Console, Postman |
 
---
 
### Repository Structure 
```
MEMORY_CHAT_APP/
├── .gradle/
├── .idea/
├── app/                                   # Android application
│   └── src/main/
│       ├── java/com/example/vmessenger/
│       │   ├── MainActivity.java
│       │   ├── login.java
│       │   ├── setting.java
│       │   ├── UserAdpter.java
│       │   ├── Users.java
│       │   ├── SemanticSearchActivity.java
│       │   ├── CategoryHistoryActivity.java
│       │   └── chat activities
│       ├── res/
│       │   ├── layout/                    # activity_main.xml, dialog_layout.xml, ...
│       │   ├── drawable/                  # mainback, search, logout, camera, chat, sett
│       │   └── values/                    # strings.xml, colors.xml, dimens.xml
│       └── AndroidManifest.xml
├── build/reports/
├── gradle/
├── semantic-backend/                      # Node.js AI backend
│   ├── node_modules/
│   ├── .gitignore
│   ├── index.js
│   ├── server.js
│   ├── package.json
│   └── package-lock.json
├── README.md
├── build.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
├── local.properties
└── settings.gradle.kts
```
---
 
### Modules
| Module | Description |
|---|---|
| **MainActivity (Home Screen)** | Entry point. Checks login, loads the user list from Firebase (RecyclerView with `UserAdpter` and `Users` model, kept up to date by a `ValueEventListener`), and opens Chat, Semantic Search, Category History and Settings. |
| **login / setting** | Registration, login, logout and settings screens. |
| **Chat Screen + Chat Tools** | Real-time messaging, plus Summarize Chat, Summary History and Categorize Chat. |
| **SemanticSearchActivity** | Natural language search, Sync Existing Messages, AI answer and matching messages with scores. |
| **CategoryHistoryActivity** | Category cards with conversation counts; tap to open conversations. |
| **Node.js Backend (`semantic-backend`)** | Receives messages and queries, calls Gemini for embeddings, summaries, categories and answers, and communicates with Pinecone. |
 
---
 
### Functional Requirements
| ID | Requirement | Description |
|---|---|---|
| FR1 | Authentication | Register, log in and log out securely. |
| FR2 | Messaging | Send and receive messages in real time. |
| FR3 | Semantic Search | Accept a natural language query and return an AI answer with matching messages and similarity scores. |
| FR4 | Sync | Allow existing messages to be indexed for semantic search. |
| FR5 | Summary | Generate a chat summary; copy, share and view history. |
| FR6 | Categorization | Assign a category with confidence and reason, and save it. |
| FR7 | Category History | Display the number of conversations in each category and open them on tap. |
 
**Non-functional requirements:** real-time message display, search results within a few seconds on an internet connection, support for Android 5.0 (API 21) and above, secure user data through Firebase rules, and a clear, readable interface.
 
---
 
### Getting Started
#### Requirements
- Android Studio (Flamingo or newer), Android SDK and Gradle
- Node.js and npm
- Firebase project with Authentication, Realtime Database and Storage
- Google Gemini API key and Pinecone API key
- Android Emulator (AVD) or a physical Android device with internet access
- Recommended system: Intel i5 or equivalent, 8 GB RAM
 
#### Run the Backend 
```bash
cd semantic-backend
npm install
node server.js
```
The Gemini and Pinecone API keys are kept on the backend.
 
#### Run the Android App
1. Open the project in Android Studio and let Gradle sync.
2. Add `google-services.json` for your Firebase project to the `app/` folder.
3. Ensure the `INTERNET` and `CAMERA` permissions are present in `AndroidManifest.xml`.
4. Run the app on an emulator or a physical device (minSdkVersion 21).
 
---
 
### How to Use
1. **Register / Login** with Firebase Authentication.
2. **Select a user** on the home screen and chat in real time.
3. Tap **Sync Existing Messages** to index older messages for search.
4. Tap the **search icon** on the home screen, type a question such as *"where is the meeting?"* and view the AI answer with matching messages and semantic match scores.
5. Open **Chat Tools** inside a chat to **Summarize Chat**, view **Summary History**, or **Categorize Chat**.
6. Tap the **folder icon** to open **Category History** and browse conversations by category.
 
### Test Cases
| No | Test Case | Input | Expected Output | Status |
|---|---|---|---|---|
| 1 | Login check | User not logged in | Redirected to login screen | Pass |
| 2 | Load users | Open home screen | Other users listed, own account hidden | Pass |
| 3 | Send message | Type and send text | Message appears in real time | Pass |
| 4 | Semantic search | "where is the meeting?" | AI answer with Lab 204 and College Library, matching messages shown | Pass |
| 5 | Typo tolerance | Message "ahld meet at the clg library" | Message matched with score 0.75 | Pass |
| 6 | Summarize chat | Tap Summarize Chat | Summary with decisions, tasks and dates | Pass |
| 7 | Categorize chat | Tap Categorize Chat | Category Education, confidence 90%, saved | Pass |
| 8 | Category history | Open category folder | Education shows 1 conversation | Pass |
| 9 | Logout | Tap logout, confirm Yes | Signed out, login screen shown | Pass |
 
---
 
### Results
- Semantic search understood the meaning of the question instead of matching exact words, including a message with spelling mistakes.
- The chat summary correctly listed the main discussion, decisions, tasks and important dates.
- The conversation was categorised as Education with 90% confidence, with a reason, and saved.
- The Category History screen showed one categorised conversation under Education.
 
---
 
### Future Enhancements
- Multimedia search: images, PDFs, voice notes and other shared media
- Smart reminders with notifications and alarms
- Group and cross-chat search
- Multilingual support for regional and mixed-language messages
- End-to-end encryption and private on-device embeddings
- Analytics dashboard with weekly insights on topics, deadlines and categories
- Voice assistant for voice queries and spoken answers
- Dark mode, widgets, and an iOS/web version
 
---
 
### Author

#### Keerthana S

 
