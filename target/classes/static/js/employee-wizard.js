document.addEventListener('DOMContentLoaded', () => {
  document.querySelectorAll('[data-clear-form]').forEach(button => {
    button.addEventListener('click', () => {
      const form = document.getElementById(button.dataset.clearForm || 'wizardForm');
      if (!form) return;
      if (!window.confirm('Clear the values currently entered on this step? Saved values are not deleted until you submit this step.')) return;
      form.querySelectorAll('input, textarea, select').forEach(field => {
        if (field.type === 'hidden' || field.type === 'button' || field.type === 'submit') return;
        if (field.type === 'checkbox' || field.type === 'radio') field.checked = false;
        else field.value = '';
        // Keep the strict word-limit state and counters in sync when clearing.
        field.dispatchEvent(new Event('input', { bubbles: true }));
        field.classList.remove('is-invalid', 'is-valid');
      });
      form.classList.remove('was-validated');
      form.querySelectorAll('[data-clear-message]').forEach(x => x.classList.add('d-none'));
    });
  });

  document.querySelectorAll('[data-photo-preview-input]').forEach(input => {
    input.addEventListener('change', () => {
      const file = input.files && input.files[0];
      if (!file) return;
      if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) return;
      const url = URL.createObjectURL(file);
      document.querySelectorAll('.js-profile-photo-preview').forEach(img => img.src = url);
    });
  });

  document.querySelectorAll('[data-next-button]').forEach(button => {
    if (!button.closest('form[data-wizard-form]') && !button.dataset.nextUrl) button.classList.add('d-none');
  });

  document.querySelectorAll('form[data-wizard-form], form[data-skill-form]').forEach(form => {
    form.addEventListener('submit', (event) => {
      if (event.defaultPrevented || !form.checkValidity()) return;
      const next = form.querySelector('button[type="submit"][data-next-button]');
      if (next) {
        next.disabled = true;
        next.innerHTML = '<span class="spinner-border spinner-border-sm me-2"></span>Saving & continuing...';
      }
    });
  });
});

// Edit-profile mode: a section is saved in place. The normal wizard navigation,
// Clear, Add Another and Continue actions are intentionally removed from the UI.
(function configureSectionEditMode() {
  const params = new URLSearchParams(window.location.search);
  if (params.get('editMode') !== 'true') return;

  document.documentElement.classList.add('profile-section-edit-mode');

  document.querySelectorAll('.wizard-actions > a, .wizard-actions [data-clear-form]').forEach(el => {
    el.classList.add('d-none');
  });

  document.querySelectorAll('form[data-wizard-form], form[data-skill-form]').forEach(form => {
    const submits = Array.from(form.querySelectorAll('button[type="submit"], input[type="submit"]'));
    if (!submits.length) return;

    // Keep the last/primary submit action and turn it into the only Save button.
    const saveButton = submits[submits.length - 1];
    submits.slice(0, -1).forEach(button => button.classList.add('d-none'));
    saveButton.classList.remove('d-none');
    saveButton.removeAttribute('name');
    saveButton.removeAttribute('value');
    saveButton.removeAttribute('data-next-button');
    if (saveButton.tagName === 'BUTTON') {
      saveButton.innerHTML = '<i class="bi bi-save me-1"></i>Save';
    } else {
      saveButton.value = 'Save';
    }
  });
})();
