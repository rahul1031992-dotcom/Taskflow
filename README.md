# TaskFlow Web App

Responsive installable PWA task manager. Features: Today/Upcoming/All/Completed views, custom lists, create/edit/complete/delete tasks, notes, due date/time, priorities, search, light/dark mode, local-first browser storage, JSON import/export, offline shell caching and optional Google Drive sync to a visible `My Drive/TaskFlow/tasks.json` file.

## Run locally
Use Python 3: `python -m http.server 8080`, then open http://localhost:8080. Service workers require HTTPS or localhost. To install on Android, deploy to an HTTPS host and use Chrome > menu > Install app / Add to Home screen.

## Google Drive OAuth setup
1. Create a Google Cloud project and enable Google Drive API.
2. Configure OAuth consent screen; add your Google account as a test user while in testing.
3. Create OAuth Client ID of type Web application.
4. Add your deployed HTTPS origin and `http://localhost:8080` to Authorized JavaScript origins.
5. In TaskFlow > Settings & backup, paste the Web Client ID ending in `.apps.googleusercontent.com` and choose Connect Google Drive.
6. Approve `drive.file`. The app creates a visible TaskFlow folder and tasks.json file in My Drive.

Do not put a client secret in browser code. The OAuth client ID is public; restrict it to your origins.

## Limitations of this MVP
Drive sync is user-triggered, not continuously automatic: browser background work is throttled and OAuth access tokens expire. The sync merges records by ID using last-write-wins timestamps and uses deletion tombstones. Robust concurrent conflict resolution, scheduled browser sync, recurring tasks, reminders, subtasks, calendar, habits, drag/drop and encryption are not included. Task content in Drive is readable JSON; do not store confidential data without adding client-side encryption and key management.


## Smart input, Google Calendar and reminders
Smart input accepts phrases such as `Review report tomorrow at 7:30 AM !high`, with date/time and priority parsing. The in-app calendar displays dated tasks by month.

Google Calendar sync is manually initiated and uses the primary calendar. Connect Google again after this update and approve the additional `calendar.events` permission. TaskFlow-created events carry a private `taskflowId` property so they can be associated with local tasks. Calendar events are imported as tasks; task edits are sent back to Google Calendar on sync.

Due-time browser notifications require notification permission. While TaskFlow remains open, it schedules reminders through the service worker. Android/Chrome may suspend timers when the app is backgrounded or closed, so exact-time delivery is not guaranteed when TaskFlow is not running. Guaranteed closed-app alarms require a push-notification backend or native Android app. Calendar sync is not continuous background sync.
