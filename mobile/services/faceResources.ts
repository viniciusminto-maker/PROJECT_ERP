/*
 * Face engine resources, bundled in the app (work offline from the first start): the face-api.js of app 2.x (with
 * TensorFlow.js inside) and the weights of the 3 models: face detector (tiny), 68 face landmarks and recognition
 * (128-number descriptor). They are the SAME files as app 2.x, so the descriptor matches the faces registered on
 * the server.
 */
import { Asset } from 'expo-asset';
import { File } from 'expo-file-system';

export interface Model {
  name: 'tinyFaceDetector' | 'faceLandmark68Net' | 'faceRecognitionNet';
  /** weights (.bin) in base64 */
  weights: string;
  /** "weights" of the TensorFlow.js manifest (name, shape, type and quantization of each tensor) */
  spec: unknown;
}

export interface Resources {
  faceApi: string;
  models: Model[];
}

type Manifest = { weights: unknown }[];

async function text(mod: number): Promise<string> {
  const asset = Asset.fromModule(mod);
  await asset.downloadAsync();
  if (!asset.localUri) throw new Error('arquivo do motor de rosto não encontrado');
  return new File(asset.localUri).text();
}

async function base64(mod: number): Promise<string> {
  const asset = Asset.fromModule(mod);
  await asset.downloadAsync();
  if (!asset.localUri) throw new Error('arquivo do motor de rosto não encontrado');
  return new File(asset.localUri).base64();
}

const spec = (m: Manifest): unknown => m[0]?.weights ?? [];

let loading: Promise<Resources> | null = null;

export function loadResources(): Promise<Resources> {
  if (!loading) {
    const loadingResources: Promise<Resources> = (async () => {
      const [faceApi, tiny, landmarks, recognizer] = await Promise.all([
        text(require('../assets/face/face-api.txt')),
        base64(require('../assets/face/tiny_face_detector_model.bin')),
        base64(require('../assets/face/face_landmark_68_model.bin')),
        base64(require('../assets/face/face_recognition_model.bin')),
      ]);
      const models: Model[] = [
        {
          name: 'tinyFaceDetector',
          weights: tiny,
          spec: spec(
            require('../assets/face/tiny_face_detector_model-weights_manifest.json') as Manifest,
          ),
        },
        {
          name: 'faceLandmark68Net',
          weights: landmarks,
          spec: spec(
            require('../assets/face/face_landmark_68_model-weights_manifest.json') as Manifest,
          ),
        },
        {
          name: 'faceRecognitionNet',
          weights: recognizer,
          spec: spec(
            require('../assets/face/face_recognition_model-weights_manifest.json') as Manifest,
          ),
        },
      ];
      return { faceApi, models };
    })().catch((error: unknown) => {
      loading = null;
      throw error;
    });
    loading = loadingResources;
    return loadingResources;
  }
  return loading;
}
