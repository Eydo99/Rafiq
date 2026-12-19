# Rafiq - Project Summary

**Rafiq** is an educational management web application built with **Spring Boot + Hibernate** (backend), **PostgreSQL** (database), and **React** (frontend). It provides tools for students to manage their academic calendar, track progress, enroll in classes, and communicate through chat.

---

## Project Tree (Code-Only Files)

### Backend (Java/Spring Boot)
```
Rafiq/backend/src/main/java/com/example/rafiq/
├── BackendApplication.java                     Spring Boot application entry
├── auth/                                       Authentication module
│   ├── api/
│   │   ├── request/                           Request DTOs for auth operations
│   │   │   ├── LoginRequest.java              Login credentials input
│   │   │   ├── SignupRequest.java             New user registration data
│   │   │   ├── VerifyMfaLoginRequest.java     MFA verification input
│   │   │   └── ...                            Additional request types (TOTP, enrollment)
│   │   └── response/                          Response DTOs for auth operations
│   │       ├── LoginChallengeAck.java         OAuth challenge response
│   │       ├── SignupAck.java                  Signup confirmation token
│   │       └── ...                             Additional responses (TOTP status, recovery codes)
│   ├── config/                                Authentication configuration classes
│   ├── controller/                            REST controllers for auth endpoints
│   └── service/                               Business logic services
├── chat/                                       Chat functionality module
│   ├── api/                                  Chat API DTOs
│   │   ├── ChatMessageResponse.java           Message data structure
│   │   ├── ChatRoomResponse.java               Room information
│   │   └── ...                                Additional responses (moderation, mute status)
│   ├── service/                              Chat business logic
│   │   ├── ChatMessageService.java             Send/manage messages
│   │   ├── ChatRoomService.java                 Manage chat rooms
│   │   └── ...                                 Audit logs, moderation, rate limiting
│   └── ...                                    Persistence and enums
├── classes/                                   Class enrollment module
│   ├── api/                                 Class API DTOs
│   │   └── ClassWorkspaceDtos.java              Data transfer objects
│   └── service/                              Enrollment business logic
│       └── ClassWorkspaceService.java             Manage enrollments, catalogs
├── dashboard/                                 Dashboard module
│   ├── api/                                  Dashboard data structures
│   │   └── DashboardDtos.java                   Calendar events, course health
│   └── service/                              Dashboard business logic
│       ├── DashboardService.java                  Main dashboard operations
│       ├── DashboardInsights.java                 Progress assessment & recommendations
│       ├── ClassPlanningService.java               Class admin features
│       └── CalendarExpander.java                    Lecture schedule expansion
├── resources/                                 Materials module
│   └── service/                              Resource management services
│       └── MaterialsService.java                  List access to materials
└── resources/                                Material response DTOs

### Frontend (React)
```
Rafiq/frontend/src/
├── App.tsx                                    React application root
├── RouteNotice.tsx                           Navigation warning component
├── components/                                Reusable UI components
│   ├── ui/                                   Basic UI primitives (Button, PillBadge)
│   └── layout/                               Page layout wrappers
├── config/                                   Application configuration
├── controllers/                              React hooks for async operations
│   └── AppConfigContext.tsx                   Theme/locale context provider
├── features/                                  Feature modules
│   ├── auth/                                 Authentication flow
│   │   ├── AuthExperience.tsx                 Login/register UI
│   │   └── EnrollmentSetupPanel.tsx            Setup OTP enrollment
│   ├── chat/                                 Chat feature
│   │   ├── ChatPage.view.tsx                  Chat room page
│   │   └── components/                        Message list, bubble, composer
│   ├── classes/                              Class management
│   │   ├── ClassWorkspace.view.tsx             Manage enrolled classes
│   │   └── ClassesPage.view.tsx                 List all classes
│   ├── dashboard/                            Dashboard feature
│   │   ├── DashboardPage.view.tsx               Main dashboard UI
│   │   └── PlannerTab.tsx                       Task & session planning
│   └── landing/                              Landing page (non-auth)
└── index.tsx                                 Application entry point
```

---

## Backend Classes, Methods, Dependencies & Algorithms

### **BackendApplication.java**
| Class Name | Description |
|------------|-------------|
| `BackendApplication` | Spring Boot application entry point. Starts the Spring framework. |

| Method | Signature | Brief Description | Dependencies | Algorithm |
|--------|-----------|-------------------|--------------|-----------|
| `main()` | `public static void main(String[] args)` | Entry point that runs Spring's ApplicationRunner | `SpringApplication` | None - simple bootstrap |

---

### **Auth Module** (Authentication & MFA)

#### `LoginRequest.java`
| Method | Signature | Brief Description | Dependencies | Algorithm |
|--------|-----------|-------------------|--------------|-----------|
| - | `class LoginRequest { String email; String password; GoogleSignupClaim claims; }` | Data transfer object for login credentials | None | None - plain DTO |

#### `SignupAck.java`
| Method | Signature | Brief Description | Dependencies | Algorithm |
|--------|-----------|-------------------|--------------|-----------|
| - | `record SignupAck(String message)` | Response indicating signup acknowledgment status | None | None - plain record |

#### `SignUpController.java`
| Method | Signature | Brief Description | Dependencies | Algorithm |
|--------|-----------|-------------------|--------------|-----------|
| `signup()` | `ResponseEntity<SignupAck> signup(SignupRequest request, HttpServletRequest httpRequest)` | Handles initial registration; sends OTP via email | `SignupOtpDeliveryService`, `HttpServletResponse` | None - REST endpoint handler |
| `resend()` | `ResponseEntity<SignupAck> resend(SignupResendRequest request)` | Sends new OTP to user's email | `SignupOtpDeliveryService` | None |
| `verify()` | `ResponseEntity<SignupAck> verify(SignupVerifyRequest request)` | Validates OTP code entered by user | `ConfirmSignupService`, `SignupAck` | String comparison |

#### `ConfirmSignupService.java`
| Method | Signature | Brief Description | Dependencies | Algorithm |
|--------|-----------|-------------------|--------------|-----------|
| `confirm()` | `boolean confirm(String email, String code)` | Verifies OTP against stored codes from Google OAuth | `IssuedCode`, `RoleRepository` | Cryptographic hash comparison (SHA-256) |

#### `StartSignupService.java`
| Method | Signature | Brief Description | Dependencies | Algorithm |
|--------|-----------|-------------------|--------------|-----------|
| `startAndSend()` | `void startAndSend(String email, String username, String password, GoogleSignupClaim claims)` | Initiates signup flow; sends OTP on enrollment confirmation | `PendingSignupRepository`, `PasswordCredentialEntity` | None - creates pending enrollment record |

#### `TotpManagementController.java`
| Method | Signature | Brief Description | Dependencies | Algorithm |
|--------|-----------|-------------------|--------------|-----------|
| `setup()` | `ResponseEntity<TotpStatusAck> setup(TotpEnrollmentRequest request)` | Starts MFA enrollment with Google's TOTP app | `TotpFactorRepository`, `SignupOtpDeliveryService` | None - REST controller |

#### `ClassMembershipChecker.java` (Interface)
| Method | Signature | Brief Description | Dependencies | Algorithm |
|--------|-----------|-------------------|--------------|-----------|
| `isMember()` | `boolean isMember(UUID classId, UUID userId)` | Checks if user belongs to a class via their enrollment record | `ClassWorkspaceQueries` | Set containment check |

#### `ChatMessageService.java`
| Method | Signature | Brief Description | Dependencies | Algorithm |
|--------|-----------|-------------------|--------------|-----------|
| `sendTextMessage()` | `public ChatMessageEntity sendTextMessage(UUID roomId, String body)` | Creates and persists a new chat message | `ChatMessageRepository`, `ChatRoomRepository`, `ClassMembershipChecker` | None - direct database save |

#### `ChatRoomService.java`
| Method | Signature | Brief Description | Dependencies | Algorithm |
|--------|-----------|-------------------|--------------|-----------|
| `getOrCreateGeneralRoom()` | `ChatRoomEntity getOrCreateGeneralRoom(UUID classId)` | Creates general chat room if it doesn't exist | `ClassMembershipChecker`, `CurrentUserProvider` | `Set.of()` check, repository lookup/insert |

---

### **Class Module** (Enrollment Management)

#### `ClassWorkspaceDtos.java`
| Class Name | Description |
|------------|-------------|
| `Items<T>` | Generic list container for API responses |
| `ClassCard` | Course card data (name, status, lecturer, pinned state, etc.) |
| `UpcomingEvent` | Next deadline information (course + event URL) |
| `ClassAnnouncement` | Class announcement metadata (title, body, author) |
| `ClassActivity` | Activity log (what changed, when, resource) |

#### `ClassWorkspaceService.java`
| Method | Signature | Brief Description | Dependencies | Algorithm |
|--------|-----------|-------------------|--------------|-----------|
| `listClasses()` | `Items<ClassCard> listClasses(UUID student)` | Lists all classes user is enrolled in | `ClassWorkspaceQueries` | Database query with projection |
| `getClassDetail()` | `ClassDetail getClassDetail(UUID student, UUID courseId)` | Fetches full class information (admins, activities, events) | `ClassWorkspaceQueries`, `ResponseStatusException` | None - direct query calls |
| `setPinned()` | `PinClassResponse setPinned(UUID student, UUID courseId, Boolean pinned)` | Toggles pin status for quick access | `ClassWorkspaceQueries`, `PinClassResponse` | Set bit flag in database |
| `requestEnrollment()` | `EnrollmentRequestItem requestEnrollment(...)` | Submits enrollment application with optional note | `ClassWorkspaceQueries`, `normalizeOptionalText` | String validation, unique constraint check |
| `cancelEnrollmentRequest()` | `void cancelEnrollmentRequest(UUID student, UUID requestId)` | Revokes pending enrollment | `ClassWorkspaceQueries` | Update status field |
| `reviewEnrollmentRequest()` | `PendingEnrollmentRequest reviewEnrollmentRequest(...)` | Approves/rejects enrollment with reason | `ClassWorkspaceQueries`, `normalizeOptionalText` | String parsing, business rule checks |

#### `DashboardInsights.java`
| Method | Signature | Brief Description | Dependencies | Algorithm |
|--------|-----------|-------------------|--------------|-----------|
| `assess()` | `Assessment assess(int lecturesTotal, int assignmentsTotal, ...)` | Calculates progress health status based on deadlines and completion | `Math.max()`, `Math.round()`, string comparison | Decision tree with thresholds |
| `recommend()` | `List<Recommendation> recommend(List<CourseHealth>, List<CalendarEvent>, StudyMetrics)` | Generates actionable recommendations (overdue, upcoming exams, workload imbalance) | `ArrayList`, `Collectors.toMap()`, `Comparator`, `Set.of()` | Multi-condition filtering and priority ranking |
| - | `isFinished(String status)` | Checks if task/event is complete | None | String equals check |
| - | `priorityRank(String priority)` | Returns priority score for sorting | None | Simple integer mapping |

---

### **Dashboard Module** (Student Planning)

#### `DashboardService.java`
| Method | Signature | Brief Description | Dependencies | Algorithm |
|--------|-----------|-------------------|--------------|-----------|
| `overview()` | `DashboardOverview overview(AuthenticatedAccount account)` | Generates full dashboard data (courses, calendar, study metrics) | `DashboardInsights`, `ClassPlanningService` | Data aggregation from multiple queries |
| `calendar()` | `Items<CalendarEvent> calendar(...)` | Fetches events for specified date range and filters | `CalendarExpander`, `TaskQueries` | Date range filtering, set operations |
| `tasks()` | `Items<Task> tasks(UUID student, String rawStatus, UUID courseId)` | Retrieves user's tasks filtered by status | `PlannerStore`, `normalizeStatusFilter` | Set membership check |
| `createTask()` | `Task createTask(UUID student, CreateTaskRequest request)` | Adds new task with title, priority, estimated time | `planner.createTask()`, `validateEstimatedMinutes()` | Input validation with range checks |

#### `DashboardInsights.java` (continued - Algorithm Details)
The `recommend()` method uses a **rule-based engine** with the following logic:
1. **Priority 1**: Flag overdue assignments (highest impact)
2. **Priority 2**: Flag assignments due in ≤3 days  
3. **Priority 3**: Flag upcoming exams for courses with <60% progress, due in ≤14 days
4. **Priority 4**: Detect workload imbalance (>3 deadlines on one day within next week)
5. **Priority 5**: Recommend studying courses with <40% progress
6. **Priority 6**: Notify if no study logged this week
7. **Priority 7**: Suggest planning sessions when deadlines exist but calendar is empty

Uses **deduplication** via LinkedHashMap and **sorting** by priority, deadline, then ID.

---

### **Resources Module** (Access Materials)

#### `MaterialsService.java`
| Method | Signature | Brief Description | Dependencies | Algorithm |
|--------|-----------|-------------------|--------------|-----------|
| `list()` | `List<MaterialItemResponse> list(UUID studentId, UUID courseId)` | Returns access materials (reference, exams, past papers) | `ResourceRepository`, `MATERIAL_KINDS` | Stream-based DTO mapping |

#### `WorkspaceResourceDtos.java`
| Class Name | Description |
|------------|-------------|
| `MaterialItemResponse` | Single material data (ID, kind, title, course name, URL) |
| `MaterialsResponse` | Full materials list response |

---

### **Chat Module** (Service Layer)

#### `ChatMessageService.java`
| Method | Signature | Brief Description | Dependencies | Algorithm |
|--------|-----------|-------------------|--------------|-----------|
| `sendTextMessage()` | `public ChatMessageEntity sendTextMessage(UUID roomId, UUID userId, String body)` | Creates message with validation (non-empty, length ≤2000 chars) | `ChatMessageRepository`, `ChatRoomRepository`, `ClassMembershipChecker`, `ChatRateLimitService` | Rate limiting via counter check |

#### `ChatRoomService.java`
| Method | Signature | Brief Description | Dependencies | Algorithm |
|--------|-----------|-------------------|--------------|-----------|
| `listRooms()` | `List<ChatRoomEntity> listRooms(UUID classId)` | Lists all rooms (General, Announcements, Subjects) | `ClassMembershipChecker`, `Collectors.toMap()` | Room creation with identity-based lookup |
| `markRoomRead()` | `ChatRoomReadResult markRoomRead(UUID roomId)` | Updates user's read cursor to latest visible message | `ChatReadStateRepository`, `ChatMessageRepository` | Find max by status + update lastReadMessageId |

---

### **Frontend Components** (React)

#### `AppConfigContext.tsx`
| Method | Signature | Brief Description | Dependencies | Algorithm |
|--------|-----------|-------------------|--------------|-----------|
| `useAppConfig()` | `AppConfigContextValue useAppConfig()` | React hook to read locale/theme context | `useContext` | Context provider pattern |

#### `AuthExperience.tsx`
| Method | Signature | Brief Description | Dependencies | Algorithm |
|--------|-----------|-------------------|--------------|-----------|
| - | `React.FC` | Login page component that handles OAuth2 Google flow | `google.oauth2.googleapi.GOAuthClient` | State management with React hooks |

#### `ClassWorkspace.view.tsx`
| Component | Description | Dependencies | Algorithm |
|-----------|-------------|--------------|-----------|
| `ClassWorkspace` | Main view for managing enrolled classes (overview, resources, settings) | `useLandingController`, API calls to backend DTOs | None - UI component with fetch logic |

#### `ChatPage.view.tsx`
| Component | Description | Dependencies | Algorithm |
|-----------|-------------|--------------|-----------|
| `ChatPage` | Chat room page showing message list and input field | `useLandingController`, WebSocket API | None - frontend event handling |

---

## Summary

The Rafiq project implements a **complete educational management system** with:

1. **Authentication**: OAuth2 + MFA (TOTP) flows via Google
2. **Class Management**: Enrollment, admin features, announcements  
3. **Chat System**: Room-based messaging with role-based access (leader/moderator/member)
4. **Dashboard**: Personalized insights, study metrics, and workload recommendations
5. **Resources**: Access to lecture materials, past papers, and exam resources

**Key Technologies**: Spring Boot 3.x, Hibernate JPA, PostgreSQL 16, React 20+ with TypeScript
