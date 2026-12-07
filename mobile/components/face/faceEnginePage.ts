/*
 * Face engine page (runs inside the WebView). It receives face-api.js and the weights from the app, opens the camera and:
 *   - on every frame sends { descriptor[128], score, box, landmarks[68] }: the app decides who it is
 *     (services/recognition.ts) and, for companies with NR-1 on, measures the expression with the 68 landmarks
 *     (services/nr1.ts);
 *   - "capture": photo (JPEG up to 720 px) + descriptor, refusing a photo with no face or more than one (document signing);
 *   - "enroll": the HR enrollment, with the same poses and filters as app 2.x (up to 12 vectors different from each other).
 * Nothing leaves the device from here: the page has no network (it only talks to the app through postMessage).
 * Protocol types are in components/face/FaceEngine.tsx.
 */
export const FACE_ENGINE_PAGE = `<!doctype html>
<html><head>
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline' 'unsafe-eval'; style-src 'unsafe-inline'; media-src blob: mediastream:; img-src blob: data:; connect-src 'none'">
<style>
  html,body{margin:0;height:100%;background:#000;overflow:hidden}
  video{position:absolute;inset:0;width:100%;height:100%;object-fit:contain}
</style>
</head><body>
<video id="v" class="mirror" autoplay muted playsinline webkit-playsinline></video>
<script>
(function(){
  var send = function(message){ window.ReactNativeWebView && window.ReactNativeWebView.postMessage(JSON.stringify(message)); };
  var active = false, reading = false, ready = false, busy = false, video = document.getElementById('v'), stream = null, side = 'user';
  function fromBase64(text){ var binary = atob(text), length = binary.length, bytes = new Uint8Array(length); for (var i = 0; i < length; i++) bytes[i] = binary.charCodeAt(i); return bytes.buffer; }
  function detectorOptions(inputSize, minScore){ return new faceapi.TinyFaceDetectorOptions({ inputSize: inputSize, scoreThreshold: minScore }); }
  function wait(ms){ return new Promise(function(resolve){ setTimeout(resolve, ms); }); }
  function normalize(vector){ var sum = 0, i; for (i = 0; i < vector.length; i++) sum += vector[i]*vector[i]; sum = Math.sqrt(sum) || 1; var out = []; for (i = 0; i < vector.length; i++) out.push(vector[i]/sum); return out; }
  function distance(a, b){ var sum = 0; for (var i = 0; i < a.length; i++){ var diff = a[i]-b[i]; sum += diff*diff; } return Math.sqrt(sum); }
  async function loadModels(models){
    var tf = faceapi.tf;
    try { await tf.setBackend('webgl'); } catch(e) {}
    await tf.ready();
    for (var i = 0; i < models.length; i++){
      var model = models[i];
      await faceapi.nets[model.name].loadFromWeightMap(tf.io.decodeWeights(fromBase64(model.weights), model.spec));
    }
    // warm-up on a blank image so the first real frame is fast
    try {
      var canvas = document.createElement('canvas'); canvas.width = 160; canvas.height = 160;
      var context = canvas.getContext('2d'); context.fillStyle = '#888'; context.fillRect(0, 0, 160, 160);
      await faceapi.detectSingleFace(canvas, detectorOptions(320, 0.9));
      await faceapi.detectSingleFace(canvas, detectorOptions(416, 0.9));
      await faceapi.computeFaceDescriptor(canvas);
    } catch(e) {}
  }
  // framing: halfway between the whole image (contain, black bars) and full screen (cover, zoom).
  // Same math as screenBox in utils/timeClock.ts (BLEND), so the face frame lands in the right place.
  var BLEND = 0.5;
  function frame(){
    var W = window.innerWidth, H = window.innerHeight, vw = video.videoWidth, vh = video.videoHeight, scale = 1;
    if (W && H && vw && vh){ var contain = Math.min(W/vw, H/vh), cover = Math.max(W/vw, H/vh); scale = (contain + (cover - contain) * BLEND) / contain; }
    video.style.transform = (side === 'user' ? 'scaleX(-1) ' : '') + 'scale(' + scale + ')';
  }
  video.addEventListener('loadedmetadata', frame);
  video.addEventListener('resize', frame);
  window.addEventListener('resize', frame);
  // opening: the camera request in progress ("start" reuses the one "open" began); generation: a close (or a newer
  // open) while getUserMedia is still pending makes the late stream be stopped instead of shown
  var opening = null, generation = 0, lastOpened = null;
  function stopStream(){
    if (stream){ try { stream.getTracks().forEach(function(track){ track.stop(); }); } catch(e) {} }
    stream = null;
  }
  function closeCamera(){
    generation++;
    opening = null;
    stopStream();
    video.srcObject = null;
  }
  function openCamera(newSide){
    var current = opening = openCameraNow(newSide, ++generation);
    current.then(function(){ lastOpened = current; }, function(){ lastOpened = current; });
    return current;
  }
  async function openCameraNow(newSide, mine){
    stopStream();
    side = newSide || side;
    var opened = await navigator.mediaDevices.getUserMedia({ audio: false, video: { facingMode: { ideal: side }, width: { ideal: 960 }, height: { ideal: 1280 }, frameRate: { ideal: 24, max: 30 } } });
    if (mine !== generation){ try { opened.getTracks().forEach(function(track){ track.stop(); }); } catch(e) {} return; }
    stream = opened;
    // no zoom: some phones open the front camera with digital zoom; set the minimum when the device allows it
    try {
      var track = stream.getVideoTracks()[0], capabilities = track && track.getCapabilities ? track.getCapabilities() : null;
      if (capabilities && capabilities.zoom && typeof capabilities.zoom.min === 'number') await track.applyConstraints({ advanced: [{ zoom: capabilities.zoom.min }] });
    } catch(e) {}
    video.srcObject = stream;
    video.classList.toggle('mirror', side === 'user');
    frame();
    await video.play().catch(function(){});
  }
  // the camera must keep running while it is on: iOS pauses the video (screen covered, app back from the background)
  // and may end the track; without this the image froze and recognition stopped after a cancelled punch
  function keepCameraAlive(){
    if (!stream || opening && opening !== lastOpened) return;
    var track = stream.getVideoTracks()[0];
    if (track && track.readyState === 'ended'){ openCamera(side).then(function(){ if (stream) send({ type: 'camera-ready' }); }, function(){}); return; }
    if (video.paused) video.play().catch(function(){});
  }
  async function readFrame(){
    keepCameraAlive();
    if (!active || reading || !ready || busy || !video.videoWidth) return;
    reading = true;
    try {
      var detection = await faceapi.detectSingleFace(video, detectorOptions(320, 0.55)).withFaceLandmarks().withFaceDescriptor();
      if (detection && detection.descriptor){
        var box = detection.detection.box, positions = detection.landmarks.positions, landmarks = [];
        for (var i = 0; i < positions.length; i++) landmarks.push(Math.round(positions[i].x * 10) / 10, Math.round(positions[i].y * 10) / 10);
        send({ type: 'reading', descriptor: Array.from(detection.descriptor), score: detection.detection.score, box: { x: box.x, y: box.y, w: box.width, h: box.height }, landmarks: landmarks, vw: video.videoWidth, vh: video.videoHeight });
      } else send({ type: 'no-face' });
    } catch(e) { send({ type: 'error', message: String(e && e.message || e) }); }
    finally { reading = false; }
  }
  function snapshot(){
    var scale = Math.min(1, 720 / Math.max(video.videoWidth, video.videoHeight)), canvas = document.createElement('canvas');
    canvas.width = Math.round(video.videoWidth * scale); canvas.height = Math.round(video.videoHeight * scale);
    canvas.getContext('2d').drawImage(video, 0, 0, canvas.width, canvas.height);
    return canvas;
  }
  // free: returns the photo even without a face read (descriptor null); the PPE term goes on anyway, like app 2.x
  async function capture(free){
    var canvas = snapshot();
    var detections = [];
    try { detections = await faceapi.detectAllFaces(canvas, detectorOptions(416, 0.5)).withFaceLandmarks().withFaceDescriptors(); } catch(e) {}
    if (!free && !detections.length) throw new Error('Nenhum rosto encontrado. Aproxime, com boa luz, e tente de novo.');
    if (!free && detections.length > 1) throw new Error('Só uma pessoa deve aparecer na foto.');
    return { photo: canvas.toDataURL('image/jpeg', 0.85), descriptor: detections.length === 1 ? Array.from(detections[0].descriptor) : null };
  }
  // HR enrollment: front + mirrored + poses; each vector sharp, of the same face (<= 0.40 from the front one) and different (>= 0.06)
  async function enroll(poses, id){
    var canvas = snapshot();
    var detections = await faceapi.detectAllFaces(canvas, detectorOptions(416, 0.5)).withFaceLandmarks().withFaceDescriptors();
    if (!detections.length) throw new Error('Nenhum rosto encontrado. Aproxime, com boa luz, e tente de novo.');
    if (detections.length > 1) throw new Error('Tem mais de um rosto na foto. Só a pessoa deve aparecer.');
    var photoUrl = canvas.toDataURL('image/jpeg', 0.88), samples = [Array.from(detections[0].descriptor)], front = normalize(samples[0]);
    var accept = function(vector){ var normalized = normalize(vector); if (distance(normalized, front) > 0.40) return false; for (var j = 0; j < samples.length; j++) if (distance(normalize(samples[j]), normalized) < 0.06) return false; samples.push(vector); return true; };
    try {
      var mirrored = document.createElement('canvas'); mirrored.width = canvas.width; mirrored.height = canvas.height;
      var mirroredContext = mirrored.getContext('2d'); mirroredContext.translate(canvas.width, 0); mirroredContext.scale(-1, 1); mirroredContext.drawImage(canvas, 0, 0);
      var mirroredDetection = await faceapi.detectSingleFace(mirrored, detectorOptions(416, 0.5)).withFaceLandmarks().withFaceDescriptor();
      if (mirroredDetection && mirroredDetection.descriptor) accept(Array.from(mirroredDetection.descriptor));
    } catch(e) {}
    for (var i = 0; i < poses.length; i++){
      send({ type: 'progress', id: id, text: poses[i], vectors: samples.length });
      await wait(900);
      var taken = 0;
      for (var attempt = 0; attempt < 6 && taken < 2 && samples.length < 12; attempt++){
        try {
          var poseDetection = await faceapi.detectSingleFace(video, detectorOptions(416, 0.6)).withFaceLandmarks().withFaceDescriptor();
          if (poseDetection && poseDetection.descriptor && (poseDetection.detection.score || 0) >= 0.75 && poseDetection.detection.box.width >= 110 && accept(Array.from(poseDetection.descriptor))) taken++;
        } catch(e) {}
        await wait(220);
      }
    }
    return { photo: photoUrl, samples: samples };
  }
  setInterval(readFrame, 120);
  window.__faceEngine = async function(message){
    try {
      if (message.type === 'open'){
        // small message: the camera opens BEFORE face-api.js and the weights (megabytes) arrive, so the image shows at
        // once; on the engine kept loaded since the app opened (models ready) it is all the punch screen waits for
        openCamera(message.side || 'user').then(function(){ if (stream) send({ type: 'camera-ready' }); },
          function(e){ if (ready) send({ type: 'camera-error', message: String(e && e.message || e) }); /* else "start" reports it */ });
      } else if (message.type === 'close'){
        // engine kept loaded with the camera off (screen closed, app in the background): frees the camera
        closeCamera();
      } else if (message.type === 'start'){
        // camera already opening ("open"); without a previous "open" it opens here, at the same time as the models.
        // camera: false = load only the models (the engine kept loaded since the app opened opens the camera later)
        var cameraOpened = message.camera === false && !opening ? Promise.resolve()
          : (opening || openCamera(message.side || 'user')).then(function(){ if (stream) send({ type: 'camera-ready' }); });
        await loadModels(message.models);
        await cameraOpened;
        ready = true; active = true;
        send({ type: 'ready' });
      } else if (message.type === 'active'){ active = !!message.value; }
      else if (message.type === 'camera'){ await openCamera(message.side); send({ type: 'reply', id: message.id, ok: true, data: { side: side } }); }
      else if (message.type === 'capture' || message.type === 'enroll'){
        busy = true;
        try {
          var result = message.type === 'capture' ? await capture(!!message.free) : await enroll(message.poses || [], message.id);
          send({ type: 'reply', id: message.id, ok: true, data: result });
        } catch(e) { send({ type: 'reply', id: message.id, ok: false, error: String(e && e.message || e) }); }
        finally { busy = false; }
      }
    } catch(e) {
      if (message && message.id) send({ type: 'reply', id: message.id, ok: false, error: String(e && e.message || e) });
      else send({ type: 'error', message: String(e && e.message || e) });
    }
  };
  send({ type: 'page-ready' });
})();
</script>
</body></html>`;
