# Troubleshooting the APK + AAB build

## Actions tab is empty / "no workflows" / workflow not found

GitHub ONLY runs workflows stored at .github/workflows/ in the **repository root**.
If your files landed inside a sub-folder (repo shows My-App-android/build.gradle
instead of build.gradle), GitHub cannot see the workflow. That nested-folder
upload was the #1 reason the old Option A appeared broken for a whole day.

Fix: start from a NEW empty repo, unzip the project (files are at the ZIP root
now — no enclosing folder), and upload everything INSIDE the unzipped folder,
including the hidden .github folder. Or skip manual upload entirely: use the
⚡ auto-build box in WebToApp Studio (paste a token once, done).
Also: .github/workflows/build.yml triggers on workflow_dispatch only —
uploading files will NOT start a build by itself. Press Actions >
"Build APK + AAB" > Run workflow.

## GitHub Actions shows a red X

Open the failed run, click the red step, and search for the line with "error:".
Common causes and their fixed forms in this project:

## Failed to find target with hash string android-34

The runner needs the API-34 SDK. The workflow installs it with the runner's
preinstalled sdkmanager:

    sdkmanager "platforms;android-34" "build-tools;34.0.0" "platform-tools"

## Could not set unknown property isMinifyEnabled

In a build.gradle Groovy file the property is:

    minifyEnabled false

not the Kotlin-DSL isMinifyEnabled. This project already uses the correct form.

## Unsupported Java version, or build requires JDK 17 / Gradle 8.7

The workflow sets up Temurin Java 17 and uses the included Gradle 8.7 wrapper
(./gradlew). In Android Studio: Settings > Build Tools > Gradle > Gradle JDK = 17.
If you ever delete the wrapper files, the workflow re-bootstraps Gradle 8.7
from services.gradle.org automatically.

## "No files found" on an artifact upload step

That means the build did not produce the expected path (for example
app-release-unsigned.apk instead of app-release.apk = signing env missing).
Check the "List build outputs" step log in the run — it prints every output file.

## I downloaded an .aab but my phone won't install it

An .aab (Android App Bundle) is for Google Play Console only — phones cannot
install it directly. Install app-release.apk from the app-release-apk artifact.

## Play Console rejects the upload / signing

Uploads must be signed with your upload key. Cloud builds auto-generate a key
on the FIRST run and give it to you in the signing-keystore-BACKUP artifact.
Download it, keep it safe forever, and add the 4 GitHub secrets described in
signing-info.txt so every later build signs with the same key.

## Install blocked on the phone

Use the signed app-release.apk (not debug, not .aab). Allow "Install unknown
apps" for your browser/Files app when prompted.
