# HANDSYNC AI — web version (six sections)

Built and verified on 15 Dec 2026 with `npm install && npm run build` (Vite 6, React 18,
@mediapipe/tasks-vision). Output in `dist/` was served locally and exercised in Chrome:
home screen renders, Gesture recognition starts the camera and loads the model from the
site's own files, no CDN request is made.

## Files
- `src/App.tsx` — the whole app: home menu with six sections, Gesture recognition
  (MediaPipe GestureRecognizer, VIDEO mode, stable label after 5 frames at 0.5), Live hand
  control (HandLandmarker + the same finger-curl maths as the Android app, plus a Web
  Bluetooth connect for the FFE0/FFE1 firmware), and placeholder screens for the other four.
- `src/app.css` — styles.
- `src/main.tsx` — entry point, imports app.css.
- `vite.config.ts` — `base: './'` so the build works from any path, including a project page.
- `prepare-assets.sh` — copies the wasm runtime out of node_modules and downloads the two
  models into `public/mediapipe/`, so the site is self-contained (37 MB dist).

## Build
    npm install
    ./prepare-assets.sh
    npm run build      # -> dist/

## Deploy on GitHub Pages (the repo the team already has)
1. Run the three commands above.
2. Copy the contents of `dist/` into a `docs/` folder at the root of the repo.
3. Repo Settings → Pages → Source: "Deploy from a branch", Branch: `main`, Folder: `/docs`,
   Save.
4. The site appears at https://aashrafremon-cloud.github.io/HandRobotWithAI/ (first deploy
   takes a minute).

Camera and Web Bluetooth both need the https URL Pages gives, and Chrome on Android.

## Not done
- No real-device test: the sandbox has no camera, so the pipeline was verified with Chrome's
  fake camera (camera opens, model runs, inference loops) but no hand was ever classified
  live. First real hand test happens on a phone.
- Sign language, team recognition, learning mode and history are placeholder screens.
