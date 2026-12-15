#!/usr/bin/env bash
# Copies the MediaPipe wasm runtime and the two models into public/mediapipe
# so the site serves them itself instead of fetching from a CDN.
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p public/mediapipe/wasm
cp node_modules/@mediapipe/tasks-vision/wasm/vision_wasm_internal.* public/mediapipe/wasm/
cp node_modules/@mediapipe/tasks-vision/wasm/vision_wasm_nosimd_internal.* public/mediapipe/wasm/
curl -L -o public/mediapipe/gesture_recognizer.task \
  https://storage.googleapis.com/mediapipe-models/gesture_recognizer/gesture_recognizer/float16/1/gesture_recognizer.task
curl -L -o public/mediapipe/hand_landmarker.task \
  https://storage.googleapis.com/mediapipe-models/hand_landmarker/hand_landmarker/float16/1/hand_landmarker.task
echo "assets ready in public/mediapipe"
