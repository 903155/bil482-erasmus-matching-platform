# Erasmus & Local Student Matching Platform

**BIL 482 Design Patterns** – TOBB ETÜ, Fall 2026
Instructor: Dr. Çiğdem Avcı

## Team – Sangre y Oro

| Name | Student No | Responsibilities (PA1) | Responsibilities (PA2) | Responsibilities (PA3) |
|---|---|---|---|---|
| Alberto Alvarez Polo | 261118082 | Project Definition Document, Software Architecture Overview (diagram + explanation) | Presentation Layer and web UI, Adapter pattern, SDD sections 6, 11, 12 | UC1 (Factory Method + Adapter), registration UI, test execution and Test Report, SDD sections 6, 9.6, 9.7, 11, 12 |
| Alejandro Blas Piris | 261118081 | Project Plan Document, Pattern–Use Case Mapping Matrix | Strategy pattern and matching algorithm, SDD sections 7, 9 | UC4 (Chain of Responsibility), moderation UI, SDD sections 7, 9.1, 9.9, 9.10 |
| Carlos Molina Perez | 261118083 | Software Requirements Specification (use cases, UML diagram, non-functional requirements), integration of architecture and pattern sections into the SRS | Observer pattern, match requests, domain and data layers, tests, build, SDD integration | UC3 (Observer), events UI and notifications, SDD integration |

Detailed workload of PA2 and PA3: [TASK_MATRIX.md](TASK_MATRIX.md)

## Project Summary

A multilingual (Turkish, English, Spanish) web platform that matches Erasmus and local students based on shared interests, skills and language goals, and lets them create and join events. Its goal is to prevent Erasmus students from staying isolated within their own groups.

## Core Use Cases

| ID | Use Case | Pattern |
|---|---|---|
| UC1 | Register & Create Profile | Factory Method + Adapter (eduroam) – **implemented in PA3** |
| UC2 | Find a Match | Strategy (+ Adapter for translation, Observer for notifications) – **implemented in PA2** |
| UC3 | Create/Join Event & Get Notified | Observer – **implemented in PA3** |
| UC4 | Report Inappropriate Content | Chain of Responsibility – **implemented in PA3** |

## Architecture

Layered Architecture: Presentation Layer → Business Layer → Data Access Layer, with external services (eduroam authentication, translation API) connected through Adapters.

## Repository Structure

```
README.md                                     This guide
TASK_MATRIX.md                                PA2 and PA3 workload distribution
build.sh / build.bat                          Build, test and package (Linux/macOS / Windows)
data/
  students.csv                                Demo student profiles
docs/
  PA1/
    1_Project_Definition.pdf                  Project Definition Document
    2_Project_Plan.pdf                        Project Plan Document
    3_Software_Requirements_Specification.pdf SRS (use cases, UML diagram, NFRs,
                                              architecture overview, pattern mapping)
    parts/                                    Individual sections integrated into the SRS
  PA2/
    SoftwareDesignDocument.pdf                Software Design Document of UC2
  PA3/
    SoftwareDesignDocument.pdf                Software Design Document v2.0 (UC1–UC4)
    PA3_Test_Report.xlsx                      Test report (automated + manual tests)
diagrams/
  use_case_diagram.png                        UML use case diagram (UC1–UC4)
  architecture_diagram.png                    Layered architecture diagram (UC1–UC4)
  factory_method_uc1.png, adapter_uc1.png     Class diagrams of the UC1 patterns
  observer_uc3.png                            Class diagram of the UC3 Observer
  chain_of_responsibility_uc4.png             Class diagram of the UC4 chain
src/
  main/java/com/sangreyoro/matching/
    presentation/                             Web server and one REST JSON controller per use case
    business/registration/                    UC1 – UserService, Factory Method (student creators)
    business/authentication/                  UC1 – Adapter pattern (eduroam)
    business/MatchingService.java             UC2 use-case service – Strategy Context
    business/strategy/                        Strategy pattern (3 matching criteria)
    business/notification/                    Observer pattern (match events)
    business/translation/                     Adapter pattern (translation API)
    business/event/                           UC3 – EventService, Observer pattern (events)
    business/report/                          UC4 – ReportService, Chain of Responsibility
    data/                                     Repositories (Data Access Layer)
    domain/  exception/  util/                Model, errors with SRS flow ids, helpers
    MatchingApplication.java                  Entry point / composition root
  main/resources/web/index.html               Web UI with 4 tabs (Turkish / English / Spanish)
  test/java/com/sangreyoro/matching/          48 traceable tests (UC1-T.., UC2-T.., UC3-T.., UC4-T..)
```

## Deliverables

### PA1 – Use Cases, Software Architecture and Pattern Mapping

| Deliverable | File |
|---|---|
| Project Definition Document | [1_Project_Definition.pdf](docs/PA1/1_Project_Definition.pdf) |
| Project Plan Document | [2_Project_Plan.pdf](docs/PA1/2_Project_Plan.pdf) |
| Software Requirements Specification | [3_Software_Requirements_Specification.pdf](docs/PA1/3_Software_Requirements_Specification.pdf) |
| Software Architecture Overview (diagram + explanation) | SRS Section 6 · [architecture_diagram.png](diagrams/architecture_diagram.png) |
| Pattern–Use Case Mapping Matrix | SRS Section 7 |
| UML Use Case Diagram | SRS Section 3.1 · [use_case_diagram.png](diagrams/use_case_diagram.png) |

### PA2 – Use Case Implementation with Design Pattern Integration (UC2 Find a Match)

| Deliverable | File |
|---|---|
| Software Design Document | [SoftwareDesignDocument.pdf](docs/PA2/SoftwareDesignDocument.pdf) |
| Source code of the selected use case | [src/](src) |
| Task matrix | [TASK_MATRIX.md](TASK_MATRIX.md) |

#### How to build and run

Requirements: **JDK 17 or newer**. No Maven, no internet connection and no third-party libraries are needed.

```bash
./build.sh          # Linux / macOS: compile, run the 18 tests, create out/matching-uc2.jar
./build.sh run      # ... and start the application
build.bat run       # Windows
java -jar out/matching-uc2.jar 8080     # run the packaged application
```

Then open **http://localhost:8080**. Suggested review scenario:

1. Logged in as **María García** (Erasmus, Spanish, learns Turkish), choose *Language Exchange*: local students who speak Turkish and learn Spanish appear first, with their score and reasons (UC2-S1…S6).
2. Switch the interface to *Español* or *Türkçe*; press **Translate** on Emre's Turkish description (UC2-A2, Adapter).
3. Send a match request to **Emre Yılmaz** (UC2-S7, S8).
4. Change the logged-in student to Emre: the notification has arrived (Observer). **Accept** it: both students are notified and see each other's contact (UC2-S9).
5. Choose **Sofía Moreno** (incomplete profile) to see exception UC2-E1. Burak (who blocked María) and Ayşe (matching disabled) are never shown (FR-2.5).

#### Where the patterns are

| Pattern | Role → class | Package |
|---|---|---|
| Strategy | Strategy `MatchingStrategy`, ConcreteStrategies `LanguageExchangeStrategy`, `HobbyMatchingStrategy`, `SportsMatchingStrategy`, Context `MatchingService` | `business/strategy` |
| Observer | Subject `MatchEventPublisher`, Observer `MatchObserver`, ConcreteObservers `InAppNotificationObserver`, `MatchAuditLogObserver` | `business/notification` |
| Adapter | Target `TranslationService`, Adapter `TranslationAdapter`, Adaptee `MockTranslationApiClient` | `business/translation` |

Each pattern class has a header comment with the pattern name, intent, motivation, improvement and measured metrics.

#### Test results

```
18 tests, 18 passed, 0 failed
[metric] average findMatches time with 1,000 students: ~2 ms (limit NFR-P.2: 3,000 ms)
```

### PA3 – Remaining Use Cases (UC1, UC3, UC4) and Project Completion

| Deliverable | File |
|---|---|
| Software Design Document v2.0 | [SoftwareDesignDocument.pdf](docs/PA3/SoftwareDesignDocument.pdf) |
| Test Report | [PA3_Test_Report.xlsx](docs/PA3/PA3_Test_Report.xlsx) |
| Source code of the remaining use cases | [src/](src) |
| Task matrix | [TASK_MATRIX.md](TASK_MATRIX.md) |

Build and run exactly as in PA2 (`build.bat run`); the build now runs **48 tests**. The page has four tabs: *Register / Profile*, *Find a Match*, *Events* and *Moderation*.

#### Demo data

| What | Values |
|---|---|
| eduroam accounts (mock) | lucia.martin@unizar.es / erasmus2026 · tom.becker@tum.de / erasmus2026 · deniz.aydin / tobb2026 · selin.koc / tobb2026 |
| Invitation codes | WELCOME-2026, BUDDY-4821 (valid) · SPRING-2025 (expired) |
| Staff for moderation | Moderator Deniz (MOD-1) · Administrator Kerem (ADM-1) |
| Events | Turkish–Spanish language café, Board games night, Friendly football match (full) |

#### Suggested review scenario

1. **UC1** – *Register / Profile*: verify `lucia.martin@unizar.es` / `erasmus2026` (Adapter), choose Erasmus, complete the profile and create the account (Factory Method). The app opens *Find a Match* as the new student. Try a wrong password three times (UC1-E1) or the code SPRING-2025 (UC1-E4).
2. **UC3** – *Events*: as Lukas Schmidt follow *Sports*; as Emre Yılmaz create a sports event; back as Lukas the notification has arrived (Observer). Join it; Emre is notified. On the full football match press *Follow*, then leave as Javier López: the follower is told a place is free (UC3-E2).
3. **UC4** – press *Report* on a profile (reason Harassment). In *Moderation*, as Moderator Deniz press *Escalate*; as Administrator Kerem press *Suspend account* (Chain of Responsibility). A report on an event with "free money" and a link is resolved at once by the automatic filter.

#### Where the new patterns are

| Pattern | Role → class | Package |
|---|---|---|
| Factory Method | Creator `StudentCreator`, Concrete creators `ErasmusStudentCreator`, `LocalStudentCreator`, Client `UserService` | `business/registration` |
| Adapter | Target `AuthenticationProvider`, Adapter `EduroamAdapter`, Adaptee `MockEduroamRadiusClient` | `business/authentication` |
| Observer | Subject `EventSubject`, Observer `EventObserver`, ConcreteObserver `StudentEventObserver`, client `EventService` | `business/event` |
| Chain of Responsibility | Handler `ReportHandler`, handlers `AutomaticFilterHandler` → `ModeratorHandler` → `AdminHandler`, Client `ReportService` | `business/report` |

#### Test results

```
48 tests, 48 passed, 0 failed
```

### Traceability conventions

Use cases are numbered UC1–UC4; their steps UCn-S1…, alternative flows UCn-A1… and exceptions UCn-E1…; functional requirements FR-n.m; non-functional requirements NFR-X.n; acceptance tests AT-UCn-m. Automated tests are numbered UCn-Tmm (UC1-T01…T10, UC2-T01…T18, UC3-T01…T10, UC4-T01…T10), manual acceptance tests AT-UCn-mm, and data validation rules DV-01…DV-12. The same identifiers are used in design documents, code comments, exception flow ids, commit messages and tests.
