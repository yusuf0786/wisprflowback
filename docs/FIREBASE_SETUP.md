# Firebase Setup (Optional)

The app compiles and runs completely offline out of the box without Firebase credentials.
To enable **Firebase Auth**, **Firestore opt-in history sync**, **Analytics**, and **Crashlytics**:

1. Create a project in the [Firebase Console](https://console.firebase.google.com/).
2. Register an Android app with package name:
   `com.wisprflowback.app`
3. Download `google-services.json` and place it at:
   `app/google-services.json`
4. In Firebase Console:
   - Enable **Authentication → Email/Password** (and optionally Google Sign-In).
   - Create a **Cloud Firestore** database with strict per-user rules:
     ```
     rules_version = '2';
     service cloud.firestore {
       match /databases/{database}/documents {
         match /users/{uid}/{document=**} {
           allow read, write: if request.auth != null && request.auth.uid == uid;
         }
       }
     }
     ```
   - Enable **Crashlytics** and **Analytics**.
5. Rebuild the project — `app/build.gradle.kts` automatically detects `app/google-services.json` and applies the Google Services and Crashlytics plugins.
