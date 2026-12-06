
# WeightTracker — Enhanced

[![Android CI](https://github.com/akilsnhu/WeightTracker-Enhanced/actions/workflows/android-ci.yml/badge.svg?branch=main)](https://github.com/akilsnhu/WeightTracker-Enhanced/actions/workflows/android-ci.yml)

## Project Overview

WeightTracker is a native Android application designed to help users
record their daily weight, monitor their progress toward personal
weight goals, and receive optional SMS notifications upon reaching
those goals.

Originally developed for CS 360: Mobile Architecture and Programming
at Southern New Hampshire University, this application was selected
for enhancement as part of the CS 499 Computer Science Capstone.

The enhanced application emphasizes maintainability, modular software
design, automated testing, data integrity, security-conscious
development, and continuous integration.

## Application Features

- User account registration and authentication
- Individual weight tracking histories
- Creation, modification, and deletion of weight records
- Chronologically ordered weight history
- Personalized goal weight management
- Progress monitoring through a weight dashboard
- Optional SMS goal achievement notifications
- Persistent local SQLite database storage
- User-specific data isolation
- Salted password hashing

## Technology Stack

| Technology | Purpose |
|---|---|
| Java | Application programming |
| XML | Android user interface layouts |
| Android SDK | Native mobile application development |
| SQLite | Local relational database |
| Android Studio | Development environment |
| Gradle 9.6.0 | Build automation |
| Android Gradle Plugin 9.4.1 | Android build configuration |
| JUnit 4 | JVM unit testing |
| AndroidX Test | Android instrumentation testing |
| Git | Version control |
| GitHub Actions | Continuous integration |

## System Requirements

- Android 14 (API level 34) or later
- Android SDK API level 37 for compilation
- Android Studio with compatible Android SDK tooling
- JDK 25 for the configured Gradle build environment
- Android emulator or compatible physical device for instrumentation tests

The application uses Java 11 source and target compatibility while
the Gradle build environment uses Java 25.

## Application Architecture

The application separates user interface operations, input validation,
database management, and notification functionality into dedicated
Java classes.

| Component | Responsibility |
|---|---|
| MainActivity | Account registration and authentication |
| DashboardActivity | Weight history, progress, and navigation |
| AddWeightActivity | Creation and modification of weight records |
| GoalWeightActivity | Personal goal weight management |
| SmsSettingsActivity | SMS notification preferences |
| SmsNotificationHelper | SMS notification functionality |
| CredentialValidator | Reusable credential validation |
| WeightValidator | Reusable weight and date validation |
| DatabaseHelper | SQLite database operations and authentication |

### Project Structure

    WeightTracker/
    ├── .github/
    │   └── workflows/
    │       └── android-ci.yml
    ├── app/
    │   ├── src/
    │   │   ├── main/
    │   │   │   ├── java/
    │   │   │   ├── res/
    │   │   │   └── AndroidManifest.xml
    │   │   ├── test/
    │   │   │   └── java/
    │   │   └── androidTest/
    │   │       └── java/
    │   └── build.gradle.kts
    ├── gradle/
    ├── build.gradle.kts
    ├── gradle.properties
    ├── gradlew
    ├── gradlew.bat
    ├── settings.gradle.kts
    └── README.md

## Installation and Build Instructions

### Clone the Repository

    git clone https://github.com/akilsnhu/WeightTracker-Enhanced.git
    cd WeightTracker-Enhanced

### Open in Android Studio

1. Launch Android Studio.
2. Select Open.
3. Navigate to the cloned repository.
4. Allow Gradle synchronization to complete.
5. Configure an Android emulator or connect a compatible device.
6. Build and run the application.

### Build from the Command Line

Windows:

    .\gradlew.bat :app:assembleDebug

Linux or macOS:

    ./gradlew :app:assembleDebug

The generated debug APK can be found in:

    app/build/outputs/apk/debug/

A debug APK is also available as an artifact from successful
GitHub Actions workflow executions.

## Capstone Enhancements

### Software Design and Engineering

The software design and engineering enhancement focuses on improving
application maintainability, testability, and development reliability.

Implemented enhancements include:

- Extraction of credential validation into a reusable utility class.
- Extraction of weight and date validation into a reusable utility class.
- Separation of validation logic from Android activity responsibilities.
- Implementation of automated JVM unit tests.
- Implementation of isolated SQLite integration tests.
- Verification of database integrity and user data isolation.
- Establishment of a Git-based version control workflow.
- Implementation of automated cloud-based continuous integration.
- Automated generation and preservation of test reports.
- Controlled verification of CI failure detection and recovery.

These improvements provide a foundation for subsequent algorithm,
data structure, and database enhancements.

## Automated Testing

The application contains two primary categories of automated tests:
JVM unit tests and Android instrumentation tests.

### Verified Test Results

Baseline verification date: November 29, 2026.

| Test Class | Tests | Passed | Failed |
|---|---:|---:|---:|
| CredentialValidatorTest | 17 | 17 | 0 |
| WeightValidatorTest | 36 | 36 | 0 |
| DatabaseHelperTest | 76 | 76 | 0 |
| ExampleUnitTest | 1 | 1 | 0 |
| ExampleInstrumentedTest | 1 | 1 | 0 |
| **Total** | **131** | **131** | **0** |

- Custom automated tests: 129
- Default example tests: 2
- JVM unit tests: 54
- Android instrumentation tests: 77
- Failed tests: 0
- Skipped tests: 0
- Test pass rate: 100%

The reported pass rate represents successful execution of the
implemented test suite and does not imply complete source code
coverage or the absence of software defects.

### Testing Scope

The automated test suite evaluates:

- Username and password validation
- Weight and date input validation
- Database initialization
- Account registration and authentication
- Weight record CRUD operations
- Chronological record ordering
- Database persistence
- Goal weight management
- SMS preference persistence
- User-specific data isolation
- Password hashing and salting behavior
- SQLite foreign key constraints
- Unique and non-null constraints
- Cascading record deletion
- Database integrity checks

### Run JVM Unit Tests

Windows:

    .\gradlew.bat :app:testDebugUnitTest

Linux or macOS:

    ./gradlew :app:testDebugUnitTest

HTML reports are generated under:

    app/build/reports/tests/testDebugUnitTest/

### Run Android Instrumentation Tests

Start an Android emulator or connect a compatible Android device
before executing the instrumentation tests.

Windows:

    .\gradlew.bat :app:connectedDebugAndroidTest

Linux or macOS:

    ./gradlew :app:connectedDebugAndroidTest

Instrumentation tests use an isolated test database to avoid
modifying the application's normal persistent data.

## Continuous Integration

GitHub Actions provides automated application compilation and
testing in an independent cloud-based environment.

The workflow executes on:

- Pushes to the main branch
- Pull requests targeting the main branch
- Manual workflow dispatch

### CI Architecture

The workflow contains two independent jobs.

#### Build and JVM Unit Tests

- Configures Java and Gradle.
- Configures the Android SDK.
- Compiles the debug application.
- Executes JVM unit tests.
- Publishes test reports and results.
- Publishes the debug APK when the job succeeds.

#### Android Instrumentation Tests

- Configures Java, Gradle, and the Android SDK.
- Enables hardware-assisted virtualization through KVM.
- Starts a headless Android API 34 emulator.
- Executes Android instrumentation tests.
- Publishes instrumentation test reports and results.

### Workflow Artifacts

Successful workflow executions produce the following artifacts:

| Artifact | Description |
|---|---|
| jvm-test-reports | Human-readable JVM HTML reports |
| jvm-test-results | Machine-readable JVM XML results |
| instrumentation-test-reports | Android instrumentation HTML reports |
| instrumentation-test-results | Android instrumentation XML results |
| weighttracker-debug-apk | Compiled debug application |

Artifacts are configured for 30-day retention, subject to
repository retention policies.

Test report upload steps are configured to execute even when
tests fail, preserving diagnostic information for investigation.

### CI Failure Detection

A controlled failure detection experiment was conducted using
a temporary Git branch.

An intentionally failing JVM test was introduced to evaluate
the pipeline's ability to detect failed assertions, report
unsuccessful execution, and preserve diagnostic artifacts.

The experimental test was subsequently removed, and the
temporary branch was deleted without merging experimental
changes into the main branch.

This experiment demonstrates a systematic approach to evaluating
automated regression detection and isolating experimental changes
from the primary development branch.

## Database Design

The application uses SQLite for persistent local data storage.

| Table | Purpose |
|---|---|
| users | Account credentials and SMS preferences |
| weights | User-specific weight records |
| goals | User-specific goal weights |

Database integrity mechanisms include:

- Primary keys
- Foreign key constraints
- Unique constraints
- Non-null constraints
- Positive weight constraints
- Cascading deletion of dependent records
- Parameterized database queries

## Security Considerations

The application implements several security-conscious practices:

- PBKDF2WithHmacSHA256 password hashing
- Individually generated 128-bit password salts
- 256-bit derived password hashes
- 120,000 password hashing iterations
- Constant-time-oriented password hash comparison
- Parameterized database queries
- User-scoped database operations
- Input validation
- Exclusion of local databases and sensitive configuration
  files from version control

## Enhancement Two: Algorithms and Data Structures

The second capstone enhancement introduces historical weight trend analysis through the implementation and evaluation of moving average algorithms.

### Implemented Features

- Conventional nested-loop moving average algorithm.
- Optimized sliding window moving average algorithm.
- Chronologically ordered primitive arrays for historical weight analysis.
- Seven-record moving average displayed on the dashboard.
- Overall weight change calculation.
- Increasing, decreasing, and stable trend classification.
- Automatic recalculation following weight record modifications.
- Input validation, insufficient-history handling, and numerical overflow detection.

### Algorithm Complexity

| Algorithm | Time Complexity | Auxiliary Space Complexity |
|---|---|---|
| Conventional moving average | O(nk) | O(1) |
| Sliding window moving average | O(n) | O(1) |

Here, n represents the number of measurements and k represents the window size. Auxiliary space excludes the output array, which requires O(n − k + 1) space when a complete window exists.

When the window size remains constant, both algorithms exhibit linear asymptotic time complexity. The primary advantage of the sliding window implementation is its ability to eliminate repeated summation as the window advances.

### Empirical Performance Evaluation

Both algorithms were evaluated using reproducible synthetic datasets, JVM warm-up, repeated measurements, alternating execution order, and median execution times.

The original benchmark study included three independent JVM executions and 600 timed algorithm executions.

For a dataset containing 100,000 measurements and a window size of 1,000:

| Metric | Conventional | Sliding Window |
|---|---:|---:|
| Representative execution time | 129.808100 ms | 0.362700 ms |
| Arithmetic operations | 99,001,000 | 199,000 |

The sliding window algorithm demonstrated an approximately 357.89x representative speedup and a 99.72% reduction in execution time for this configuration.

The maximum observed numerical difference across the original benchmark configurations was approximately 4.89 × 10^-12 pounds.

These measurements demonstrate computational scalability under synthetic workloads and do not represent guaranteed improvements in end-to-end Android application performance.

Detailed methodology, results, limitations, and supporting evidence are available in the [benchmark documentation](docs/benchmarks/README.md).

### Automated Testing

The algorithms enhancement introduces 26 additional JVM unit tests covering:

- Independently calculated expected results.
- Boundary conditions.
- Invalid input handling.
- Numerical overflow detection.
- Input preservation.
- Algorithm equivalence.
- Deterministic randomized datasets.
- Floating-point precision.

The enhanced application contains 80 JVM unit tests and 77 Android instrumentation tests, for a total of 157 automated tests.

### Design Trade-offs

Primitive double arrays provide constant-time indexed access and avoid object boxing overhead. Maintaining a running window sum reduces redundant computations but introduces potential accumulated floating-point rounding error.

Both algorithms produce complete moving average series, although the current dashboard only displays the most recent average and its directional relationship to the preceding average. This design supports potential future historical visualization while introducing additional output storage requirements.

### Known Limitations

- The application does not currently implement database encryption
  at rest beyond the protections provided by Android.
- Password hashing parameters should be periodically reviewed
  against contemporary security recommendations.
- User-scoped database operations depend on the application
  supplying the correct authenticated user identifier.
- SMS functionality depends on device capabilities and permissions.
- Automated tests do not establish complete code coverage.
- The CI emulator does not verify real-world SMS delivery.
- Further security analysis and performance benchmarking are
  opportunities for future improvement.

## Enhancement Three: Database Optimization

The database enhancement expands WeightTracker's SQLite architecture to improve data management, security, recoverability, and query performance.

### Persistent Notification Management

- Introduced a relational notifications table with foreign key constraints.
- Implemented persistent goal-achievement notifications.
- Added notification history, unread counts, read timestamps, and deletion functionality.
- Implemented user-scoped notification operations.
- Introduced non-destructive database migration from schema versions 1 and 2 to version 3.

### Encrypted Backup and Restoration

- Implemented password-protected backups using AES-256-GCM authenticated encryption.
- Utilized PBKDF2-HMAC-SHA256 with 600,000 iterations for key derivation.
- Integrated Android's Storage Access Framework for backup export and import.
- Implemented transactional restoration with rollback protection.
- Excluded account credentials and phone numbers from exported backups.
- Performed backup processing on a background thread.

### Database Performance Optimization

Introduced composite SQLite indexes to optimize user-specific weight and notification retrieval.

Benchmark results demonstrated:

- Improved retrieval performance in five of six experimental comparisons.
- Up to 3.28x faster weight retrieval.
- A 57.99% reduction in weight retrieval time at 100,000 records.
- A 42.49% reduction in notification retrieval time at 100,000 records.
- Identical query results and ordering across all indexed and unindexed comparisons.

Detailed methodology, results, and experimental limitations are available in [Database Indexing and Performance Analysis](docs/database/README.md).

### Automated Testing

The database enhancement introduced 37 additional regression tests covering:

- Authenticated encryption and decryption.
- Backup creation and restoration.
- Transactional rollback.
- Database schema migration.
- Notification persistence.
- Account isolation.
- Referential integrity.

A separate, opt-in instrumentation benchmark evaluates database query performance.

The enhanced application successfully integrates with the existing GitHub Actions continuous integration workflow.

## Academic Context

This project was developed as part of the Bachelor of Science
in Computer Science program at Southern New Hampshire University.

- Original course: CS 360 — Mobile Architecture and Programming
- Enhancement course: CS 499 — Computer Science Capstone
- Author: Akil Akbar

## Portfolio

Computer Science ePortfolio:

https://akilsnhu.github.io/

## AI Assistance Disclosure

OpenAI ChatGPT was used as a development and educational
assistance tool during the capstone enhancement process,
including implementation guidance, test development,
troubleshooting, CI configuration, and documentation assistance.
