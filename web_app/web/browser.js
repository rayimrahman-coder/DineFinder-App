'use strict';
(() => {
  const options = { enableHighAccuracy: true, timeout: 12000, maximumAge: 5000 };
  const serialize = fix => JSON.stringify({latitude:fix.coords.latitude, longitude:fix.coords.longitude});
  let cameraRequest = 0;
  let stream;
  window.dinefinder = {
    request: async (url, payload, key) => {
      const headers = payload ? {'Content-Type':'application/json',apikey:key} : {};
      if (payload && key.startsWith('eyJ')) headers.Authorization = 'Bearer '+key;
      const r = await fetch(url,{method:payload?'POST':'GET',body:payload||undefined,headers,
        signal:AbortSignal.timeout(15000)});
      if (!r.ok) throw new Error('The service returned HTTP '+r.status);
      return r.text();
    },
    locate: () => new Promise((resolve,reject) => {
      if (!navigator.geolocation) return reject(new Error('Location is unavailable.'));
      navigator.geolocation.getCurrentPosition(fix=>resolve(serialize(fix)),reject,options);
    }),
    watch: (update,error) => navigator.geolocation.watchPosition(fix=>update(serialize(fix)),error,options),
    unwatch: id => navigator.geolocation.clearWatch(id),
    startCamera: async (video, compass) => {
      const request = ++cameraRequest;
      if (!window.isSecureContext || !navigator.mediaDevices?.getUserMedia) {
        throw new Error('Camera access requires a supported browser on HTTPS.');
      }
      const pending = navigator.mediaDevices.getUserMedia({
        video: {facingMode:{ideal:'environment'}}, audio:false,
      });
      if (compass && typeof DeviceOrientationEvent !== 'undefined' && DeviceOrientationEvent.requestPermission) {
        // Request both permissions from the tap. Never hold camera access behind the compass prompt.
        try { DeviceOrientationEvent.requestPermission().catch(() => {}); } catch (_) {}
      }
      const next = await pending;
      if (request !== cameraRequest) { next.getTracks().forEach(t=>t.stop()); return false; }
      stream?.getTracks().forEach(t=>t.stop());
      stream = next;
      video.srcObject = next;
      return true;
    },
    stopCamera: () => {
      ++cameraRequest;
      stream?.getTracks().forEach(t=>t.stop());
      stream = undefined;
    },
    speak: text => { if (window.speechSynthesis) { speechSynthesis.cancel(); speechSynthesis.speak(new SpeechSynthesisUtterance(text)); } },
    silence: () => window.speechSynthesis?.cancel(),
    heading: () => window.dinefinder.currentHeading ?? -1,
  };
  window.addEventListener('deviceorientationabsolute', e => {
    if (e.alpha != null) window.dinefinder.currentHeading = (360-e.alpha)%360;
  });
  window.addEventListener('deviceorientation', e => {
    if (Number.isFinite(e.webkitCompassHeading)) window.dinefinder.currentHeading = e.webkitCompassHeading;
  });
  window.addEventListener('pagehide', () => { window.dinefinder.stopCamera(); window.dinefinder.silence(); });
})();
