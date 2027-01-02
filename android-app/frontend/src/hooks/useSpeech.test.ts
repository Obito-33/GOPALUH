import { beforeEach, expect, it, vi } from 'vitest';

const harness = vi.hoisted(() => ({ cleanups: [] as (() => void)[] }));
vi.mock('react', () => ({
  useState: (initial: unknown) => [initial, vi.fn()],
  useRef: (initial: unknown) => ({ current: initial }),
  useCallback: (callback: unknown) => callback,
  useEffect: (effect: () => void | (() => void)) => {
    const cleanup = effect();
    if (cleanup) harness.cleanups.push(cleanup);
  },
}));
vi.mock('../lib/api', () => ({
  fetchSpeechHealth: () => Promise.resolve({ available: true }),
  transcribeAudio: vi.fn(),
}));
import { useSpeech } from './useSpeech';

beforeEach(() => { harness.cleanups.length = 0; vi.unstubAllGlobals(); });

it('releases a microphone granted after the component unmounts', async () => {
  const stop = vi.fn();
  let grant!: (stream: unknown) => void;
  vi.stubGlobal('navigator', { mediaDevices: { getUserMedia: () => new Promise(resolve => { grant = resolve; }) } });
  const speech = useSpeech();
  const starting = speech.startRecording();
  harness.cleanups[0]();
  grant({ getTracks: () => [{ stop }] });
  await starting;
  expect(stop).toHaveBeenCalledOnce();
});

it('releases the microphone if the recorder cannot start', async () => {
  const stop = vi.fn();
  vi.stubGlobal('navigator', { mediaDevices: { getUserMedia: async () => ({ getTracks: () => [{ stop }] }) } });
  vi.stubGlobal('MediaRecorder', class { constructor() { throw new Error('unsupported'); } });
  await useSpeech().startRecording();
  expect(stop).toHaveBeenCalledOnce();
});

it('stops an active recording and its tracks on unmount', async () => {
  const stopTrack = vi.fn();
  const stopRecorder = vi.fn();
  vi.stubGlobal('navigator', { mediaDevices: { getUserMedia: async () => ({ getTracks: () => [{ stop: stopTrack }] }) } });
  vi.stubGlobal('MediaRecorder', class {
    state = 'recording';
    start() {}
    stop() { stopRecorder(); }
  });
  await useSpeech().startRecording();
  harness.cleanups[0]();
  expect(stopRecorder).toHaveBeenCalledOnce();
  expect(stopTrack).toHaveBeenCalledOnce();
});
