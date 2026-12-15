import { useCallback, useEffect, useRef, useState } from 'react';
import { FilesetResolver, GestureRecognizer, HandLandmarker } from '@mediapipe/tasks-vision';

type Section = 'home' | 'hand' | 'gesture' | 'sign' | 'team' | 'learn' | 'history';
type Finger = 'thumb' | 'index' | 'middle' | 'ring' | 'pinky';

const fingers: Finger[] = ['thumb', 'index', 'middle', 'ring', 'pinky'];
const fingerLabels: Record<Finger, string> = {
    thumb: 'Thumb', index: 'Index', middle: 'Middle', ring: 'Ring', pinky: 'Pinky'
};
const ASSET = import.meta.env.BASE_URL;
const WASM_DIR = `${ASSET}mediapipe/wasm`;
const GESTURE_MODEL = `${ASSET}mediapipe/gesture_recognizer.task`;
const HAND_MODEL = `${ASSET}mediapipe/hand_landmarker.task`;

const SECTIONS: { id: Section; title: string; note: string }[] = [
    { id: 'hand', title: 'Live hand control', note: 'Camera to ESP32 hand mirroring' },
    { id: 'gesture', title: 'Gesture recognition', note: 'Open palm, fist, victory, thumbs up' },
    { id: 'sign', title: 'Sign language assistant', note: 'Finger-spelled letters into words' },
    { id: 'team', title: 'Team recognition', note: "Each member's gesture shows their card" },
    { id: 'learn', title: 'Learning mode', note: 'Copy the target gesture' },
    { id: 'history', title: 'History and statistics', note: 'Every recognised gesture, counted' }
];

/* ---------- gesture labels ---------- */

const NONE = 'None';
const FRIENDLY: Record<string, string> = {
    Closed_Fist: 'Fist',
    Open_Palm: 'Open palm',
    Pointing_Up: 'Pointing up',
    Thumb_Down: 'Thumbs down',
    Thumb_Up: 'Thumbs up',
    Victory: 'Victory',
    ILoveYou: 'I love you'
};
function friendlyName(label: string | null): string {
    if (!label || label === NONE) return 'No gesture';
    return FRIENDLY[label] ?? label.replace(/_/g, ' ');
}

/* ---------- finger curl maths (same as the Android app) ---------- */

function jointAngle(a: any, b: any, c: any): number {
    const u = [a.x - b.x, a.y - b.y, a.z - b.z];
    const v = [c.x - b.x, c.y - b.y, c.z - b.z];
    const dot = u[0] * v[0] + u[1] * v[1] + u[2] * v[2];
    const nu = Math.hypot(u[0], u[1], u[2]);
    const nv = Math.hypot(v[0], v[1], v[2]);
    if (!nu || !nv) return 0;
    return (Math.acos(Math.max(-1, Math.min(1, dot / (nu * nv)))) * 180) / Math.PI;
}
const JOINTS: Record<Finger, [number, number, number]> = {
    thumb: [1, 2, 4], index: [5, 6, 8], middle: [9, 10, 12], ring: [13, 14, 16], pinky: [17, 18, 20]
};
function curlsFromLandmarks(l: any[]): Record<Finger, number> {
    const out = { thumb: 0, index: 0, middle: 0, ring: 0, pinky: 0 } as Record<Finger, number>;
    for (const f of fingers) {
        const [a, b, c] = JOINTS[f];
        out[f] = Math.max(0, Math.min(180, Math.round((150 - jointAngle(l[a], l[b], l[c])) * 1.55)));
    }
    return out;
}

/* ---------- camera ---------- */

function useCamera() {
    const videoRef = useRef<HTMLVideoElement | null>(null);
    const streamRef = useRef<MediaStream | null>(null);
    const [running, setRunning] = useState(false);
    const [error, setError] = useState('');

    const start = useCallback(async () => {
        setError('');
        try {
            if (!window.isSecureContext) throw new Error('Camera needs an https page.');
            if (!navigator.mediaDevices?.getUserMedia) throw new Error('This browser has no camera access.');
            const stream = await navigator.mediaDevices.getUserMedia({
                video: { facingMode: 'user', width: { ideal: 1280 }, height: { ideal: 720 } },
                audio: false
            });
            streamRef.current = stream;
            if (videoRef.current) {
                videoRef.current.srcObject = stream;
                await videoRef.current.play();
            }
            setRunning(true);
            return true;
        } catch (e: any) {
            const name = e?.name ?? 'CameraError';
            if (name === 'NotAllowedError') setError('Camera permission was blocked. Allow the camera for this site and try again.');
            else if (name === 'NotFoundError') setError('No camera was found on this device.');
            else if (name === 'NotReadableError') setError('The camera is busy in another app.');
            else setError(e?.message || name);
            return false;
        }
    }, []);

    const stop = useCallback(() => {
        streamRef.current?.getTracks().forEach((t) => t.stop());
        streamRef.current = null;
        if (videoRef.current) videoRef.current.srcObject = null;
        setRunning(false);
    }, []);

    useEffect(() => () => stop(), [stop]);
    return { videoRef, running, error, start, stop };
}

/* ---------- gesture recognition ---------- */

function GestureRecognition() {
    const camera = useCamera();
    const recognizerRef = useRef<GestureRecognizer | null>(null);
    const rafRef = useRef(0);
    const candidate = useRef({ label: NONE, count: 0 });
    const [stable, setStable] = useState(NONE);
    const [score, setScore] = useState(0);
    const [handVisible, setHandVisible] = useState(false);
    const [status, setStatus] = useState('Model not loaded yet');
    const [busy, setBusy] = useState(false);

    const loadModel = useCallback(async () => {
        if (recognizerRef.current) return true;
        setStatus('Loading the gesture model…');
        try {
            const vision = await FilesetResolver.forVisionTasks(WASM_DIR);
            let recognizer: GestureRecognizer;
            try {
                recognizer = await GestureRecognizer.createFromOptions(vision, {
                    baseOptions: { modelAssetPath: GESTURE_MODEL, delegate: 'GPU' },
                    runningMode: 'VIDEO',
                    numHands: 1,
                    minHandDetectionConfidence: 0.5,
                    minHandPresenceConfidence: 0.5,
                    minTrackingConfidence: 0.5
                });
            } catch {
                recognizer = await GestureRecognizer.createFromOptions(vision, {
                    baseOptions: { modelAssetPath: GESTURE_MODEL, delegate: 'CPU' },
                    runningMode: 'VIDEO',
                    numHands: 1
                });
            }
            recognizerRef.current = recognizer;
            setStatus('Model ready (bundled with the site)');
            return true;
        } catch (e: any) {
            setStatus(`Could not load the gesture model: ${e?.message ?? e}`);
            return false;
        }
    }, []);

    const loop = useCallback(() => {
        const video = camera.videoRef.current;
        const recognizer = recognizerRef.current;
        if (!video || !recognizer) return;
        if (video.readyState >= 2) {
            const now = performance.now();
            let result;
            try {
                result = recognizer.recognizeForVideo(video, now);
            } catch {
                result = undefined;
            }
            const top = result?.gestures?.[0]?.[0];
            const label = top?.categoryName ?? NONE;
            const conf = top?.score ?? 0;
            const seen = label && conf >= 0.5 ? label : NONE;
            const c = candidate.current;
            if (seen === c.label) c.count += 1;
            else {
                c.label = seen;
                c.count = 1;
            }
            if (c.count >= 5) {
                setStable(c.label);
                setScore(conf);
            }
            setHandVisible(!!result?.landmarks?.length);
        }
        rafRef.current = requestAnimationFrame(loop);
    }, [camera.videoRef]);

    const startAll = useCallback(async () => {
        setBusy(true);
        const ok = await loadModel();
        if (ok) {
            const camOk = await camera.start();
            if (camOk) {
                rafRef.current = requestAnimationFrame(loop);
                setStatus('Camera active. Show one hand to the front camera.');
            } else {
                setStatus('Model ready, but the camera did not start.');
            }
        }
        setBusy(false);
    }, [camera, loadModel, loop]);

    const stopAll = useCallback(() => {
        cancelAnimationFrame(rafRef.current);
        camera.stop();
        candidate.current = { label: NONE, count: 0 };
        setStable(NONE);
        setScore(0);
        setHandVisible(false);
        setStatus('Camera stopped.');
    }, [camera]);

    useEffect(
        () => () => {
            cancelAnimationFrame(rafRef.current);
            recognizerRef.current?.close();
        },
        []
    );

    return (
        <div className="pane">
            <div className="camera-box">
                <video ref={camera.videoRef} className={camera.running ? '' : 'hidden'} muted playsInline />
                {!camera.running && <div className="camera-empty">Camera off</div>}
            </div>
            <div className="readout">
                <div className="readout-label">Recognised gesture</div>
                <div className="readout-value">{friendlyName(stable)}</div>
                <div className="readout-meta">
                    {handVisible ? `confidence ${Math.round(score * 100)}%` : 'no hand in view'}
                </div>
            </div>
            <p className="status">{camera.error || status}</p>
            <div className="row">
                <button className="btn" type="button" onClick={startAll} disabled={busy || camera.running}>
                    {busy ? 'Starting…' : 'Start camera'}
                </button>
                <button className="btn ghost" type="button" onClick={stopAll} disabled={!camera.running}>
                    Stop
                </button>
            </div>
            <p className="note">
                Everything runs on the phone. The model and the wasm runtime are served from this site, so the demo
                keeps working on bad wifi.
            </p>
        </div>
    );
}

/* ---------- live hand control ---------- */

function LiveHandControl() {
    const camera = useCamera();
    const landmarkerRef = useRef<HandLandmarker | null>(null);
    const charRef = useRef<any>(null);
    const rafRef = useRef(0);
    const valuesRef = useRef<Record<Finger, number>>({ thumb: 0, index: 0, middle: 0, ring: 0, pinky: 0 });
    const lastSendRef = useRef(0);
    const counterRef = useRef({ count: 0, since: 0 });
    const handSeenAtRef = useRef(0);
    const [values, setValues] = useState<Record<Finger, number>>({ thumb: 0, index: 0, middle: 0, ring: 0, pinky: 0 });
    const [status, setStatus] = useState('Model not loaded yet');
    const [busy, setBusy] = useState(false);
    const [deviceName, setDeviceName] = useState('');
    const [connected, setConnected] = useState(false);
    const [armed, setArmed] = useState(false);
    const [lastSent, setLastSent] = useState('');
    const [lastSentAt, setLastSentAt] = useState(0);
    const [sendRate, setSendRate] = useState(0);
    const [tick, setTick] = useState(0);
    const history = useRef<string[]>([]);

    // re-render once a second so the "last command" age and the rate stay honest
    useEffect(() => {
        const id = window.setInterval(() => setTick((t) => t + 1), 500);
        return () => window.clearInterval(id);
    }, []);

    const loadModel = useCallback(async () => {
        if (landmarkerRef.current) return true;
        setStatus('Loading the hand model…');
        try {
            const vision = await FilesetResolver.forVisionTasks(WASM_DIR);
            const options = {
                baseOptions: { modelAssetPath: HAND_MODEL, delegate: 'GPU' as const },
                runningMode: 'VIDEO' as const,
                numHands: 1
            };
            try {
                landmarkerRef.current = await HandLandmarker.createFromOptions(vision, options);
            } catch {
                // phones without WebGL fall back to the CPU delegate
                landmarkerRef.current = await HandLandmarker.createFromOptions(vision, {
                    ...options,
                    baseOptions: { modelAssetPath: HAND_MODEL, delegate: 'CPU' as const }
                });
            }
            setStatus('Hand model ready (bundled with the site)');
            return true;
        } catch (e: any) {
            setStatus(`Could not load the hand model: ${e?.message ?? e}`);
            return false;
        }
    }, []);

    const sendPacket = useCallback((packet: string) => {
        const characteristic = charRef.current;
        if (!characteristic) return false;
        try {
            const bytes = new TextEncoder().encode(packet);
            const write = characteristic.properties?.writeWithoutResponse && characteristic.writeValueWithoutResponse
                ? characteristic.writeValueWithoutResponse(bytes)
                : characteristic.writeValue(bytes);
            Promise.resolve(write).catch((err: any) => {
                setArmed(false);
                setStatus(`Servo command failed: ${err?.message ?? 'write rejected'}`);
            });
            lastSendRef.current = performance.now();
            setLastSent(packet);
            setLastSentAt(performance.now());
            const counter = counterRef.current;
            counter.count += 1;
            const now = performance.now();
            if (now - counter.since >= 1000) {
                setSendRate(Math.round((counter.count * 1000) / (now - counter.since)));
                counter.count = 0;
                counter.since = now;
            }
            return true;
        } catch (e: any) {
            setArmed(false);
            setStatus(`Servo command failed: ${e?.message ?? 'write rejected'}`);
            return false;
        }
    }, []);

    const loop = useCallback(() => {
        const video = camera.videoRef.current;
        const landmarker = landmarkerRef.current;
        if (!video || !landmarker) return;
        if (video.readyState >= 2) {
            let result;
            try {
                result = landmarker.detectForVideo(video, performance.now());
            } catch {
                result = undefined;
            }
            const hand = result?.landmarks?.[0];
            const now = performance.now();
            if (hand) {
                const curls = curlsFromLandmarks(hand);
                valuesRef.current = curls;
                handSeenAtRef.current = now;
                setValues(curls);
                if (charRef.current && now - lastSendRef.current >= 50) {
                    const v = curls;
                    sendPacket([v.thumb, v.index, v.middle, v.ring, v.pinky].join(','));
                }
            } else if (charRef.current && now - handSeenAtRef.current > 800 && lastSent !== 'STOP') {
                // hand gone: stop the servos and drop the arming
                sendPacket(JSON.stringify({ command: 'STOP' }));
                setLastSent('STOP');
                setStatus('Hand lost · STOP sent to the servos');
            }
        }
        rafRef.current = requestAnimationFrame(loop);
    }, [camera.videoRef, sendPacket, lastSent]);

    const startAll = useCallback(async () => {
        setBusy(true);
        if (await loadModel()) {
            if (await camera.start()) {
                rafRef.current = requestAnimationFrame(loop);
                setStatus('Camera active. Connect the ESP32 to drive the servos.');
            }
        }
        setBusy(false);
    }, [camera, loadModel, loop]);

    const stopAll = useCallback(() => {
        cancelAnimationFrame(rafRef.current);
        if (charRef.current) sendPacket(JSON.stringify({ command: 'STOP' }));
        camera.stop();
        setArmed(false);
        setStatus('Camera stopped, servos stopped.');
    }, [camera, sendPacket]);

    const connectBle = useCallback(async () => {
        const nav = navigator as any;
        if (!nav.bluetooth) {
            setStatus('Web Bluetooth is not available in this browser. Use Chrome on Android.');
            return;
        }
        try {
            const device = await nav.bluetooth.requestDevice({
                filters: [{ services: ['0000ffe0-0000-1000-8000-00805f9b34fb'] }],
                optionalServices: ['0000ffe0-0000-1000-8000-00805f9b34fb']
            });
            device.addEventListener('gattserverdisconnected', () => {
                charRef.current = null;
                setConnected(false);
                setArmed(false);
                setDeviceName('');
                setStatus('ESP32 disconnected · servos disarmed');
            });
            const server = await device.gatt.connect();
            const service = await server.getPrimaryService('0000ffe0-0000-1000-8000-00805f9b34fb');
            charRef.current = await service.getCharacteristic('0000ffe1-0000-1000-8000-00805f9b34fb');
            setConnected(true);
            setDeviceName(device.name ?? 'ESP32');
            setStatus('Connected. Arm the output to start moving the servos.');
        } catch (e: any) {
            if (e?.name !== 'NotFoundError') setStatus(e?.message ?? 'Bluetooth connection failed');
        }
    }, []);

    const disconnectBle = useCallback(() => {
        if (charRef.current) sendPacket(JSON.stringify({ command: 'STOP' }));
        try {
            charRef.current?.service?.device?.gatt?.disconnect();
        } catch {
            /* already gone */
        }
        charRef.current = null;
        setConnected(false);
        setArmed(false);
        setDeviceName('');
        setStatus('Disconnected · servos stopped');
    }, [sendPacket]);

    const toggleArm = useCallback(() => {
        if (!connected) {
            setStatus('Connect the ESP32 first.');
            return;
        }
        if (!camera.running) {
            setStatus('Start the camera first.');
            return;
        }
        setArmed((was) => {
            const next = !was;
            if (!next) sendPacket(JSON.stringify({ command: 'STOP' }));
            setStatus(next ? 'Armed · servos follow your hand now' : 'Disarmed · servos stopped');
            return next;
        });
    }, [camera.running, connected, sendPacket]);

    useEffect(
        () => () => {
            cancelAnimationFrame(rafRef.current);
            landmarkerRef.current?.close();
        },
        []
    );

    const ageSeconds = lastSentAt ? Math.max(0, (performance.now() - lastSentAt) / 1000) : null;
    const streaming = armed && connected && camera.running;

    return (
        <div className="pane">
            <div className="camera-box">
                <video ref={camera.videoRef} className={camera.running ? '' : 'hidden'} muted playsInline />
                {!camera.running && <div className="camera-empty">Camera off</div>}
                {camera.running && (
                    <div className="hud">
                        <span>{connected ? `linked · ${deviceName}` : 'no link'}</span>
                        <span>{streaming ? `sending ${sendRate} Hz` : 'not sending'}</span>
                    </div>
                )}
            </div>

            <div className="link-card">
                <div className="link-row">
                    <span className="link-label">ESP32 link</span>
                    <span className={connected ? 'pill ok' : 'pill off'}>{connected ? `connected · ${deviceName}` : 'not connected'}</span>
                </div>
                <div className="link-row">
                    <span className="link-label">Servo output</span>
                    <span className={streaming ? 'pill ok' : 'pill off'}>{streaming ? `streaming ${sendRate} Hz` : 'disarmed'}</span>
                </div>
                <div className="link-row">
                    <span className="link-label">Last command</span>
                    <span className="link-value">
                        {lastSent ? `${lastSent}${ageSeconds !== null ? ` · ${ageSeconds.toFixed(1)}s ago` : ''}` : 'nothing sent yet'}
                    </span>
                </div>
                <div className="link-row">
                    <span className="link-label">Next packet</span>
                    <span className="link-value">
                        {[values.thumb, values.index, values.middle, values.ring, values.pinky].join(',')}
                    </span>
                </div>
            </div>

            <div className="finger-list">
                {fingers.map((f) => (
                    <div className="finger" key={f}>
                        <span className="finger-name">{fingerLabels[f]}</span>
                        <span className="finger-bar">
                            <span style={{ width: `${Math.round((values[f] / 180) * 100)}%` }} />
                        </span>
                        <span className="finger-value">{values[f]}°</span>
                    </div>
                ))}
            </div>

            <p className="status">{camera.error || status}</p>
            <div className="row">
                <button className="btn" type="button" onClick={startAll} disabled={busy || camera.running}>
                    {busy ? 'Starting…' : 'Start camera'}
                </button>
                <button className="btn ghost" type="button" onClick={connected ? disconnectBle : connectBle}>
                    {connected ? 'Disconnect ESP32' : 'Connect ESP32'}
                </button>
            </div>
            <div className="row">
                <button className={armed ? 'btn danger' : 'btn'} type="button" onClick={toggleArm} disabled={!connected || !camera.running}>
                    {armed ? 'Stop servos' : 'Arm servos'}
                </button>
                <button className="btn ghost" type="button" onClick={stopAll} disabled={!camera.running}>
                    Stop everything
                </button>
            </div>
            <p className="note">
                Values are the five finger angles, thumb to pinky, sent as one short packet at up to 20 per second on the
                FFE0/FFE1 service. Nothing moves until you arm it, and losing the hand stops the servos.
            </p>
        </div>
    );
}

/* ---------- placeholders ---------- */

const PLACEHOLDER: Record<string, { title: string; body: string }> = {
    sign: {
        title: 'Sign language assistant',
        body: 'The camera will read finger-spelled letters one at a time, collect them into a word, show the word and speak it aloud. It builds on the gesture recognition screen.'
    },
    team: {
        title: 'Team recognition',
        body: "Each team member gets one distinct hand gesture. When the camera recognises it, the app shows that member's name, number and photo. It needs the gesture list and the photos from the team."
    },
    learn: {
        title: 'Learning mode',
        body: 'The app shows a target gesture, you copy it, and it tells you whether you matched it and for how long.'
    },
    history: {
        title: 'History and statistics',
        body: 'A running log of recognised gestures with counts per gesture and simple statistics, stored on the phone.'
    }
};

function Placeholder({ id }: { id: string }) {
    const p = PLACEHOLDER[id];
    return (
        <div className="pane">
            <h2 className="pane-title">{p.title}</h2>
            <p className="pane-body">{p.body}</p>
            <p className="badge">Not implemented yet</p>
        </div>
    );
}

/* ---------- app shell ---------- */

export default function App() {
    const [page, setPage] = useState<Section>('home');

    const go = (next: Section) => {
        setPage(next);
        window.scrollTo({ top: 0 });
    };

    const title = SECTIONS.find((s) => s.id === page)?.title ?? 'HANDSYNC AI';

    return (
        <div className="app">
            <header className="top">
                <div className="brand">
                    <span className="brand-mark">HS</span>
                    <div>
                        <strong>HANDSYNC AI</strong>
                        <small>robotic hand · on-device AI</small>
                    </div>
                </div>
                {page !== 'home' && (
                    <button className="btn ghost small" type="button" onClick={() => go('home')}>
                        Back to sections
                    </button>
                )}
            </header>

            {page === 'home' ? (
                <main className="home">
                    <h1 className="home-title">Choose a section</h1>
                    <p className="home-sub">Six parts of the project. Gesture recognition works today; the rest are screens.</p>
                    <nav className="menu">
                        {SECTIONS.map((s) => (
                            <button key={s.id} className="menu-item" type="button" onClick={() => go(s.id)}>
                                <span className="menu-title">{s.title}</span>
                                <span className="menu-note">{s.note}</span>
                            </button>
                        ))}
                    </nav>
                    <p className="note">Runs entirely in the browser. Nothing is uploaded and nothing is saved.</p>
                </main>
            ) : (
                <main className="page">
                    <h1 className="page-title">{title}</h1>
                    {page === 'gesture' && <GestureRecognition />}
                    {page === 'hand' && <LiveHandControl />}
                    {page !== 'gesture' && page !== 'hand' && <Placeholder id={page} />}
                </main>
            )}
        </div>
    );
}
