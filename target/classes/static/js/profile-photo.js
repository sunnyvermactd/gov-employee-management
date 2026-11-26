document.addEventListener('DOMContentLoaded', () => {
  const input = document.getElementById('profilePhotoInput');
  const preview = document.getElementById('profilePhotoPreview');
  const headerPhoto = document.getElementById('profilePhoto');
  const allProfilePhotos = () => document.querySelectorAll('.js-profile-photo-preview, #profilePhoto');
  const uploadBtn = document.getElementById('uploadProfilePhoto');
  const removeBtn = document.getElementById('removeProfilePhoto');
  const error = document.getElementById('profilePhotoError');
  const success = document.getElementById('profilePhotoSuccess');
  const progressWrap = document.getElementById('profilePhotoProgressWrap');
  const progress = document.getElementById('profilePhotoProgress');
  if (!input || !uploadBtn) return;

  const show = (el, message) => { el.textContent = message || ''; el.classList.toggle('d-none', !message); };
  const resetMessages = () => { show(error, ''); show(success, ''); };

  const defaultAvatar = '/images/default-avatar.svg';
  // The wizard page is /employees/{id}/profile/{step}; the upload endpoint is
  // /employees/{id}/profile/photo. Never derive the endpoint by appending /photo
  // to window.location.pathname because that produces /profile/personal/photo.
  const photoUrl = input.dataset.photoUrl;
  if (!photoUrl) {
    show(error, 'Profile photo upload is not configured correctly. Please refresh the page.');
    return;
  }
  const configured = input.dataset.maxSize || '5MB';
  const maxBytes = /^([0-9]+(?:\.[0-9]+)?)\s*(KB|MB|GB)?$/i.test(configured) ? (() => { const m = configured.match(/^([0-9]+(?:\.[0-9]+)?)\s*(KB|MB|GB)?$/i); const n = Number(m[1]); const unit = (m[2] || 'B').toUpperCase(); return n * ({B:1,KB:1024,MB:1024*1024,GB:1024*1024*1024}[unit]); })() : 5 * 1024 * 1024;
  const maxLabel = document.getElementById('profilePhotoMaxSize');
  const allowed = ['image/jpeg', 'image/png', 'image/webp'];
  let selectedFile = null;

  input.addEventListener('change', () => {
    resetMessages();
    selectedFile = input.files && input.files[0];
    if (!selectedFile) return;
    if (!allowed.includes(selectedFile.type)) { selectedFile = null; input.value = ''; show(error, 'Please select a JPG, PNG or WEBP image.'); return; }
    if (selectedFile.size > maxBytes) { selectedFile = null; input.value = ''; show(error, `The selected image is larger than ${maxLabel ? maxLabel.textContent : configured}.`); return; }
    const reader = new FileReader();
    reader.onload = e => { preview.src = e.target.result; };
    reader.readAsDataURL(selectedFile);
  });

  uploadBtn.addEventListener('click', () => {
    resetMessages();
    if (!selectedFile) { show(error, 'Please select a photo before uploading.'); return; }
    const formData = new FormData();
    formData.append('photo', selectedFile);
    const xhr = new XMLHttpRequest();
    xhr.open('POST', photoUrl, true);
    xhr.setRequestHeader('Accept', 'application/json');
    progressWrap.classList.remove('d-none');
    uploadBtn.disabled = true; removeBtn.disabled = true;
    xhr.upload.onprogress = e => { if (!e.lengthComputable) return; const pct = Math.round(e.loaded * 100 / e.total); progress.style.width = pct + '%'; progress.textContent = pct + '%'; };
    xhr.onload = () => {
      uploadBtn.disabled = false; removeBtn.disabled = false; progressWrap.classList.add('d-none');
      if (xhr.status >= 200 && xhr.status < 300) {
        const data = JSON.parse(xhr.responseText);
        const url = data.photoUrl || `${photoUrl}?v=${Date.now()}`;
        allProfilePhotos().forEach(img => img.src = url); preview.src = url; removeBtn.classList.remove('d-none'); input.value = ''; selectedFile = null;
        show(success, data.message || 'Profile photo uploaded successfully.');
      } else {
        let message = 'Unable to upload profile photo.';
        try {
          const data = JSON.parse(xhr.responseText || '{}');
          message = data.message || data.error || message;
        } catch (_) {
          if (xhr.responseText) message = xhr.responseText.replace(/<[^>]*>/g, ' ').replace(/\s+/g, ' ').trim().slice(0, 300) || message;
        }
        show(error, message);
      }
    };
    xhr.onerror = () => { uploadBtn.disabled = false; removeBtn.disabled = false; progressWrap.classList.add('d-none'); show(error, 'Unable to upload profile photo. Please try again.'); };
    xhr.send(formData);
  });

  removeBtn.addEventListener('click', () => {
    if (!confirm('Remove this employee profile photo?')) return;
    resetMessages();
    removeBtn.disabled = true;
    fetch(photoUrl, { method: 'DELETE', headers: { 'X-Requested-With': 'XMLHttpRequest', 'Accept': 'application/json' } })
      .then(async r => { const data = await r.json().catch(() => ({})); if (!r.ok) throw new Error(data.message || 'Unable to remove profile photo.'); return data; })
      .then(data => { allProfilePhotos().forEach(img => img.src = defaultAvatar); preview.src = defaultAvatar; removeBtn.classList.add('d-none'); show(success, data.message || 'Profile photo removed successfully.'); })
      .catch(e => show(error, e.message))
      .finally(() => { removeBtn.disabled = false; });
  });
});
