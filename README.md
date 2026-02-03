# LoginApp

Passwordless login with email + OTP. Enter email, get a 6-digit code by email, enter it to sign in. After login you see a session screen with a live timer and a logout button.

**Stack:** Kotlin, Jetpack Compose, ViewModel + UI state, Coroutines. No backend—OTP is generated locally and sent via SMTP (e.g. Gmail).

## Setup

1. Open in Android Studio and sync Gradle.
2. Run on device or emulator (min SDK 24).

**SMTP (sending OTP by email):** Set your sender email and Gmail app password in `app/build.gradle.kts`:

- Create a [Gmail App Password](https://support.google.com/accounts/answer/185833) (2-Step Verification required).
- In `defaultConfig` (or under `buildTypes { debug { ... } }`), set:
  - `buildConfigField("String", "SMTP_SENDER_EMAIL", "\"your@gmail.com\"")`
  - `buildConfigField("String", "SMTP_APP_PASSWORD", "\"your-16-char-app-password\"")`

Don’t commit real app passwords. Default is Gmail (smtp.gmail.com:587, STARTTLS).

## OTP rules

- 6 digits, 60s expiry, 3 attempts per code.
- OTP data is stored per email in a map (key = normalized email).
- New OTP (Send / Resend) replaces the previous one and resets attempts.
- Countdown and attempts are shown on the OTP screen; Resend is enabled when expired, no attempts left, or in the last 30s.

## Data and flow

- **OtpManager:** Map of email → OtpEntry (otp, createdAtMillis, attemptsLeft). Generates OTP, validates it, enforces expiry and attempt count. Uses a Mutex so access is thread-safe.
- **AuthState (sealed):** Login (email input), OtpSent (OTP input + countdown), Session (timer + logout). Single source of truth; UI only reads state and calls ViewModel methods.
- **Session timer:** Start time is in AuthState.Session. The screen uses `remember(sessionStartMillis)` and `mutableStateOf(0L)` for elapsed seconds, and `LaunchedEffect(sessionStartMillis)` to tick every second. Timer survives recomposition and stops when you logout (screen switches back to Login).

## Analytics (Timber)

Timber is used for the required “SDK” integration: dependency added, initialized in `LoginApp` (DebugTree in debug, no-op in release). `AnalyticsLogger` logs: OTP generated, OTP validation success, OTP validation failure, Logout (with masked email and session duration). Events show up in Logcat in debug.

## Project layout

- **MainActivity** – Compose content; one ViewModel, state drives which screen is shown (Login / OtpSent / Session).
- **LoginApp** – Application class; plants Timber.
- **analytics/AnalyticsLogger.kt** – Timber logging for auth events.
- **data/** – OtpManager, OtpMailer interface, SmtpConfig, SmtpOtpMailer (sends OTP via SMTP).
- **viewmodel/** – AuthState (sealed), AuthViewModel (state flow, send OTP, verify, logout).
- **ui/** – LoginScreen, OtpScreen, SessionScreen (state + callbacks only).

## Edge cases

Expired OTP, wrong OTP, and no attempts left show an error and allow Resend. Resend issues a new OTP and resets attempts. Screen rotation is fine because state lives in the ViewModel.
