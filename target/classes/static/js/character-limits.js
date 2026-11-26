// Qualifications & Training: enforce total character limits, including whitespace.
// Keep limits in sync with the HTML maxlength attributes and backend validateMax().
(() => {
  'use strict';

  document.querySelectorAll('input[data-max-chars], textarea[data-max-chars]').forEach((input, index) => {
    const max = Number(input.dataset.maxChars);
    if (!Number.isSafeInteger(max) || max <= 0) return;
    const label = input.closest('[class*="col-"]')?.querySelector('label')?.textContent
      ?.replace('*', '').trim() || 'This field';
    const feedback = document.createElement('div');
    feedback.id = `character-limit-feedback-${index}`;
    feedback.className = 'form-text';
    feedback.setAttribute('role', 'status');
    feedback.setAttribute('aria-live', 'polite');
    input.insertAdjacentElement('afterend', feedback);
    const describedBy = input.getAttribute('aria-describedby');
    input.setAttribute('aria-describedby', [describedBy, feedback.id].filter(Boolean).join(' '));

    // Keep existing oversize data visible for correction; do not silently truncate it.
    let lastValid = input.value.length <= max ? input.value : null;
    let rejected = false;
    const message = `${label}: maximum ${max} characters allowed, including spaces.`;

    function render() {
      const invalid = input.value.length > max;
      input.setCustomValidity(invalid ? message : '');
      input.classList.toggle('is-invalid', invalid);
      feedback.className = invalid || rejected ? 'invalid-feedback d-block' : 'form-text';
      feedback.textContent = invalid ? `${message} Current value has ${input.value.length} characters; shorten it to save.`
        : rejected ? `${message} Extra characters were blocked.`
        : `${input.value.length} / ${max} characters`;
    }

    input.addEventListener('beforeinput', event => {
      if (!event.cancelable || event.isComposing || !event.inputType?.startsWith('insert')) return;
      if (typeof event.data !== 'string') return; // input fallback handles other paste paths.
      const start = input.selectionStart ?? input.value.length;
      const end = input.selectionEnd ?? input.value.length;
      const proposed = input.value.slice(0, start) + event.data + input.value.slice(end);
      if (proposed.length > max) {
        event.preventDefault();
        rejected = true;
        render();
      } else {
        rejected = false;
        render();
      }
    });

    function enforce(event) {
      if (event?.isComposing) return;
      if (input.value.length > max) {
        if (lastValid !== null) {
          input.value = lastValid; // Undo autofill, paste or script-based oversized input.
          try { input.setSelectionRange(input.value.length, input.value.length); } catch (_) { }
        }
        rejected = true;
      } else {
        lastValid = input.value;
        rejected = false;
      }
      render();
    }
    input.addEventListener('input', enforce);
    input.addEventListener('change', enforce);
    input.addEventListener('compositionend', enforce);
    input.form?.addEventListener('submit', event => {
      if (input.value.length > max) {
        event.preventDefault();
        rejected = true;
        render();
        input.focus();
      }
    }, true);
    input.form?.addEventListener('reset', () => {
      queueMicrotask(() => {
        lastValid = input.value.length <= max ? input.value : null;
        rejected = false;
        render();
      });
    });
    render();
  });
})();
