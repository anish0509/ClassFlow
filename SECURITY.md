# Security & Privacy Policy

ClassFlow is designed as a **local-first** academic planner. All user data stays on your device unless you explicitly export a backup or connect your own Gemini API key.

## Data Storage & Key Protection
- **Timetables, attendance, tasks, exams, and syllabus items:** Stored locally in **Room (SQLite)** on Android and native **SQLite3** on iOS. No developer server, login, ad SDK, or telemetry exists.
- **Gemini API Keys (BYOK):** Encrypted at rest using **Android Keystore (`AES-256-GCM`)** on Android and the **iOS Keychain** on iOS. Keys are never written to backups, `.cf1` archives, `.json` exports, or QR codes.
- **AI Requests:** When you supply a Gemini key and send a prompt, only the prompt context and attached photo/PDF required to answer your request are sent directly from your device to Google's Gemini API. Without a key, Flow AI runs 100% offline.

## Reporting a Vulnerability
If you discover a security vulnerability, please **do not** open a public issue containing exploit details or sensitive data. Email the maintainer directly:

- **Email:** [anish.kmr0509@gmail.com](mailto:anish.kmr0509@gmail.com)

Include a brief description, affected platform/version (`Android` or `iOS`), and steps to reproduce.
