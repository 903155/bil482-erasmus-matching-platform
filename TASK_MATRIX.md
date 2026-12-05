# Task Matrix

**Team:** Sangre y Oro – Alberto Alvarez Polo (261118082), Alejandro Blas Piris (261118081), Carlos Molina Perez (261118083)

## Project Assignment 3 (PA3)

**Remaining use cases:** UC1 – Register & Create Profile (Factory Method + Adapter) · UC3 – Create/Join Event & Get Notified (Observer) · UC4 – Report Inappropriate Content (Chain of Responsibility)

### 1. Implementation

| # | Task | Files / packages | Responsible |
|---|---|---|---|
| P3-I1 | Factory Method: StudentCreator, ErasmusStudentCreator, LocalStudentCreator, StudentCreators (UC1-S6, S8) | `business/registration/` | Alberto Alvarez Polo |
| P3-I2 | Adapter: AuthenticationProvider, EduroamAdapter, mock eduroam service (UC1-S4, E1, E2) | `business/authentication/` | Alberto Alvarez Polo |
| P3-I3 | UserService: two-step registration, invitation codes, drafts, profile editing (UC1-A1, A2, E3, E4, E5) | `business/registration/UserService.java` | Alberto Alvarez Polo |
| P3-I4 | UC1 data and domain: Account, InvitationCode, account and code repositories, `UserRepository.save()` | `domain/`, `data/` | Alberto Alvarez Polo |
| P3-I5 | UC1 presentation: RegistrationController, one controller per context in WebServer, Register / Profile tab | `presentation/`, `web/index.html` | Alberto Alvarez Polo |
| P3-I6 | Observer: EventSubject, EventObserver, StudentEventObserver, EventChange (UC3-S3…S10, A1, A2, E2, E5) | `business/event/` | Carlos Molina Perez |
| P3-I7 | EventService: create, edit, cancel, search, join, leave, follow (UC3-S1…S9, E1…E4) | `business/event/EventService.java` | Carlos Molina Perez |
| P3-I8 | UC3 data and domain: Event, EventCategory, EventStatus, event repository with demo events, notification order | `domain/`, `data/` | Carlos Molina Perez |
| P3-I9 | UC3 presentation: EventController, notifications read/unread, Events tab | `presentation/`, `web/index.html` | Carlos Molina Perez |
| P3-I10 | Chain of Responsibility: ReportHandler, AutomaticFilterHandler, ModeratorHandler, AdminHandler, ModerationChain (UC4-S3…S6, E4) | `business/report/` | Alejandro Blas Piris |
| P3-I11 | ReportService and ModerationActions: submit, decide, escalate, notifications (UC4-S1…S8, A1, A2, E1…E3) | `business/report/` | Alejandro Blas Piris |
| P3-I12 | UC4 data and domain: Report, reasons, statuses, queues, decisions, staff, report repository | `domain/`, `data/` | Alejandro Blas Piris |
| P3-I13 | UC4 presentation: ReportController, Report form, Moderation tab | `presentation/`, `web/index.html` | Alejandro Blas Piris |
| P3-I14 | Composition root: wiring of each use case | `MatchingApplication.java` | each author for their own use case |
| P3-I15 | Pattern comments with intent, motivation, improvement and metrics | all pattern classes | each author for their own classes |

### 2. Tests and build

| # | Task | Files | Responsible |
|---|---|---|---|
| P3-T1 | UC1 automated tests UC1-T01…T10 and fixture | `RegistrationTest.java`, `RegistrationApiTest.java`, `RegistrationFixture.java` | Alberto Alvarez Polo |
| P3-T2 | UC3 automated tests UC3-T01…T10 and fixture | `EventTest.java`, `EventApiTest.java`, `EventFixture.java` | Carlos Molina Perez |
| P3-T3 | UC4 automated tests UC4-T01…T10 and fixture | `ReportTest.java`, `ReportApiTest.java`, `ReportFixture.java` | Alejandro Blas Piris |
| P3-T4 | Build scripts: paths with spaces, new test classes, `.gitignore` | `build.bat`, `build.sh`, `.gitignore` | Alberto Alvarez Polo |
| P3-T5 | Execution of all automated and manual acceptance tests, Test Report | `docs/PA3/PA3_Test_Report.xlsx` | Alberto Alvarez Polo |

### 3. Software Design Document v2.0 (`docs/PA3/SoftwareDesignDocument.pdf`)

| Sections | Responsible |
|---|---|
| Cover, 1–5, 8, 10, 13–19 | Carlos Molina Perez |
| 6 Architectural design, 11 User interface, 12 External interfaces | Alberto Alvarez Polo |
| 7 Component design, 9.1, 9.10 | Alejandro Blas Piris |
| 9.6 Factory Method, 9.7 Adapter (eduroam) | Alberto Alvarez Polo |
| 9.8 Observer (events) | Carlos Molina Perez |
| 9.9 Chain of Responsibility | Alejandro Blas Piris |
| Figures: architecture, Factory Method, Adapter / Observer / Chain of Responsibility | Alberto / Carlos / Alejandro |
| Review of the document | Alberto Alvarez Polo, Alejandro Blas Piris |
| Integration, formatting, this task matrix | Carlos Molina Perez |

### 4. Summary of effort (PA3)

| Member | Main contribution |
|---|---|
| Alberto Alvarez Polo | UC1 (Factory Method, Adapter), registration UI, build fixes, test execution and Test Report, README, SDD sections 6, 9.6, 9.7, 11, 12 |
| Alejandro Blas Piris | UC4 (Chain of Responsibility), moderation UI, UC4 tests, SDD sections 7, 9.1, 9.9, 9.10 |
| Carlos Molina Perez | UC3 (Observer), events UI and notifications, UC3 tests, SDD integration and sections 1–5, 8, 9.8, 10, 13–19, task matrix |

## Project Assignment 2 (PA2)

**Selected use case:** UC2 – Find a Match · **Patterns:** Strategy, Adapter, Observer
**Team:** Sangre y Oro – Alberto Alvarez Polo (261118082), Alejandro Blas Piris (261118081), Carlos Molina Perez (261118083)

### 1. Implementation

| # | Task | Files / packages | Responsible |
|---|---|---|---|
| I-1 | Strategy pattern: strategy interface, three matching strategies, strategy registry | `src/main/java/.../business/strategy/` | Alejandro Blas Piris |
| I-2 | Use-case service UC2-S1…S6 (`findMatches`, eligibility rules, ranking) | `business/MatchingService.java` (search part) | Alejandro Blas Piris |
| I-3 | Match requests UC2-S7…S9, UC2-A3 (`sendRequest`, `respond`) | `business/MatchingService.java` (request part) | Carlos Molina Perez |
| I-4 | Observer pattern: publisher, observer interface, in-app and audit-log observers | `business/notification/` | Carlos Molina Perez |
| I-5 | Adapter pattern: translation interface, adapter, mock third-party API, description service (UC2-A2, UC2-E4) | `business/translation/` | Alberto Alvarez Polo |
| I-6 | Domain model and exception hierarchy with SRS flow ids | `domain/`, `exception/` | Carlos Molina Perez |
| I-7 | Data Access Layer: repositories, CSV loader, demo data | `data/` (package), `data/students.csv` | Carlos Molina Perez |
| I-8 | Presentation Layer: web server, REST JSON API, static files | `presentation/` | Alberto Alvarez Polo |
| I-9 | Web user interface in Turkish, English and Spanish | `src/main/resources/web/index.html` | Alberto Alvarez Polo |
| I-10 | Composition root (Dependency Injection), JSON writer, logging | `MatchingApplication.java`, `util/` | Carlos Molina Perez |
| I-11 | Pattern comments with intent, motivation, improvement and metrics | all pattern classes | each author for their own classes |

### 2. Tests and build

| # | Task | Files | Responsible |
|---|---|---|---|
| T-1 | Dependency-free test kit (runner + assertions) | `src/test/java/.../testkit/` | Carlos Molina Perez |
| T-2 | Strategy unit tests UC2-T01…T03 | `StrategyTest.java` | Alejandro Blas Piris |
| T-3 | Service tests UC2-T04…T10, T14, T16 (incl. performance) | `MatchingServiceTest.java`, `Fixture.java` | Carlos Molina Perez |
| T-4 | Adapter / Observer / data tests UC2-T11…T13, T15, T17 | `PatternTest.java` | Carlos Molina Perez |
| T-5 | End-to-end HTTP test UC2-T18 | `ApiTest.java` | Alberto Alvarez Polo |
| T-6 | Build scripts and packaging | `build.sh`, `build.bat`, `.gitignore` | Carlos Molina Perez |

### 3. Software Design Document (`docs/PA2/SoftwareDesignDocument.pdf`)

| Sections | Responsible |
|---|---|
| 1–5 Introduction, overview, context, features, assumptions | Carlos Molina Perez |
| 6 Architectural design | Alberto Alvarez Polo |
| 7 Component design, sequence and state diagrams | Alejandro Blas Piris |
| 8 Data design (ER, storage, DFD, validation) | Carlos Molina Perez |
| 9 Design patterns and metrics | Alejandro Blas Piris |
| 10 Implementation notes | Carlos Molina Perez |
| 11–12 User interface, external interfaces | Alberto Alvarez Polo |
| 13–18 Performance, errors and logging, testability, deployment, change log, future work | Carlos Molina Perez |
| Review of the document | Alberto Alvarez Polo, Alejandro Blas Piris |
| Integration, formatting, README, this task matrix | Carlos Molina Perez |

### 4. Summary of effort

| Member | Main contribution |
|---|---|
| Alberto Alvarez Polo | Presentation Layer, web UI, Adapter pattern, API test, SDD sections 6, 11, 12 |
| Alejandro Blas Piris | Strategy pattern, matching algorithm, strategy tests, SDD sections 7, 9 |
| Carlos Molina Perez | Observer pattern, requests, domain and data layers, test kit and most tests, build, SDD integration |
