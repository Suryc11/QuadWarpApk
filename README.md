# Quad Warp Android app

This is a native Android app for live camera preview, four-corner perspective correction, horizontal flip, brightness/contrast/saturation adjustments, and PNG export.

## Build it on GitHub (Windows PC; no Android Studio or local Android SDK required)

The repository includes a GitHub Actions workflow. GitHub's Linux runner downloads the Android build tools and compiles the debug APK in the cloud.

### 1. Create a GitHub account / repository

1. Go to https://github.com and sign in.
2. Click the **+** in the upper-right, then **New repository**.
3. Repository name: `QuadWarpApk` (or any name you prefer).
4. Choose **Private** if you want the source code private, or **Public** if you are happy for it to be visible.
5. Tick **Add a README file** only if you are creating the repository directly on GitHub. If so, you will later replace it with this project's README; easiest is to leave it unticked.
6. Click **Create repository**.

### 2. Put this project on GitHub

**Simplest method (upload in the GitHub website):**

1. Open the new, empty repository page.
2. Click **Add file** → **Upload files**.
3. On your PC, extract the downloaded ZIP first.
4. Open the extracted `QuadWarpApk` folder. Select everything inside it, including the `.github` folder, `app` folder, and the root Gradle files. Drag those items onto GitHub's upload area. Do not upload the outer `QuadWarpApk` folder itself; upload its contents.
5. Scroll down to **Commit changes**.
6. Enter a message such as `Add Quad Warp Android project`.
7. Leave **Commit directly to the main branch** selected, then click **Commit changes**.

Important: `.github` is a hidden-style folder in some Windows views. If you cannot see it, turn on **View → Show → Hidden items** in File Explorer. The workflow file must end up at `.github/workflows/build-apk.yml` at the repository root.

**Alternative method (Git in PowerShell):**

1. Extract the ZIP.
2. Open the extracted `QuadWarpApk` folder in File Explorer.
3. Click the address bar, type `powershell`, and press Enter.
4. Run these commands, replacing the URL with your repository's actual HTTPS URL:

```powershell
git init
git branch -M main
git add .
git commit -m "Add Quad Warp Android project"
git remote add origin https://github.com/YOUR-USERNAME/QuadWarpApk.git
git push -u origin main
```

If Git says your identity is unknown, set it once with your own details:

```powershell
git config --global user.name "Your Name"
git config --global user.email "YOUR-GITHUB-EMAIL"
```

Then repeat the commit and push commands. If GitHub asks you to authenticate, follow its browser sign-in prompt. A normal GitHub account password is not accepted for Git HTTPS pushes; use the browser/device login or a personal access token if prompted.

### 3. Let GitHub build the APK

1. Open your repository on GitHub.
2. Click the **Actions** tab.
3. You should see **Build Quad Warp APK**. Click it.
4. If no run has started, click the workflow, then **Run workflow**, choose `main`, and click the green **Run workflow** button.
5. Click the newest run. Wait for the job to finish. A successful build has a green tick.
6. Scroll to the bottom of that run page. Under **Artifacts**, click `quad-warp-debug-apk` to download it.
7. GitHub downloads a ZIP file. Extract it; inside is `app-debug.apk`.

If the run has a red X, click the failed job and expand the red error step. The error text will show what needs fixing; you can share that text with ChatGPT.

### 4. Install the APK on your Android phone

1. Transfer `app-debug.apk` to your phone (USB cable, cloud drive, or another file-transfer method).
2. Open the APK using your phone's Files app.
3. If Android asks, allow your Files app to **Install unknown apps**.
4. Confirm **Install**.
5. Open **Quad Warp** and allow camera access when asked.

## App controls

- Tap four corners on the camera preview in any order; the app sorts them into top-left, top-right, bottom-right, bottom-left for the perspective transform.
- Drag a green numbered point to fine-tune it.
- **Flip H** mirrors the preview and clears the selected points so you can reselect them.
- **Reset points** clears the quad.
- Brightness, contrast and saturation sliders affect the warped output.
- **Save PNG** writes the current warped image to `Pictures/QuadWarp`.

## Notes

- This is a debug APK intended for personal testing. It is not signed for Play Store release.
- Camera permission is requested by Android at runtime. If denied, enable it under Android Settings → Apps → Quad Warp → Permissions → Camera.
- The camera preview is live. The warped output refreshes periodically while four points are selected.
- The app needs an Android device with a camera.
