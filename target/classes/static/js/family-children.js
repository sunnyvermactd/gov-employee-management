// Each child is a single indexed bean: sons[0].name + sons[0].dateOfBirth.
// Renumber BOTH inputs together when rows are added or removed.
(() => {
  const types = {sons: 'Son', daughters: 'Daughter'};
  Object.entries(types).forEach(([type, label]) => {
    const container = document.getElementById(`${type}List`);
    if (!container) return;
    const reindex = () => {
      container.querySelectorAll('.js-child-row').forEach((row, index) => {
        const name = row.querySelector('.js-child-name');
        const dob = row.querySelector('.js-child-dob');
        name.name = `${type}[${index}].name`;
        dob.name = `${type}[${index}].dateOfBirth`;
        dob.required = !!name.value.trim();
      });
    };
    function createRow() {
      const row = document.createElement('div');
      row.className = 'border rounded-3 p-3 mb-2 js-child-row';
      const fields = document.createElement('div'); fields.className = 'row g-2';
      const nameCol = document.createElement('div'); nameCol.className = 'col-md-6';
      const nameLabel = document.createElement('label'); nameLabel.className = 'form-label small'; nameLabel.textContent = `${label}'s Name`;
      const name = document.createElement('input'); name.type = 'text'; name.maxLength = 100;
      name.className = 'form-control js-child-name'; name.placeholder = `${label}'s Name`;
      nameCol.append(nameLabel, name);
      const dobCol = document.createElement('div'); dobCol.className = 'col-md-6';
      const dobLabel = document.createElement('label'); dobLabel.className = 'form-label small'; dobLabel.textContent = `${label}'s Date of Birth`;
      const dob = document.createElement('input'); dob.type = 'date'; dob.className = 'form-control js-child-dob';
      dobCol.append(dobLabel, dob); fields.append(nameCol, dobCol);
      const remove = document.createElement('button'); remove.type = 'button';
      remove.className = 'btn btn-sm btn-outline-danger mt-2 js-remove-child'; remove.textContent = `Remove ${label}`;
      row.append(fields, remove); container.append(row); reindex(); name.focus();
    }
    document.querySelector(`[data-add-child="${type}"]`)?.addEventListener('click', () => {
      if (container.querySelectorAll('.js-child-row').length >= 30) {
        window.alert(`Maximum 30 ${label.toLowerCase()} records allowed.`); return;
      }
      createRow();
    });
    container.addEventListener('click', evt => {
      if (evt.target.closest('.js-remove-child')) {evt.target.closest('.js-child-row')?.remove(); reindex();}
    });
    container.addEventListener('input', evt => {
      if (evt.target.matches('.js-child-name')) reindex();
    });
    // Reject date-only rows (and future dates) before form submission; backend repeats validation.
    container.closest('form')?.addEventListener('submit', event => {
      for (const row of container.querySelectorAll('.js-child-row')) {
        const name = row.querySelector('.js-child-name');
        const dob = row.querySelector('.js-child-dob');
        dob.setCustomValidity(''); name.setCustomValidity('');
        if (dob.value && !name.value.trim()) name.setCustomValidity(`${label}'s name is required when date of birth is entered.`);
        if (name.value.trim() && !dob.value) dob.setCustomValidity(`${label}'s date of birth is required.`);
        if (dob.value && dob.value > [new Date().getFullYear(), String(new Date().getMonth() + 1).padStart(2, '0'), String(new Date().getDate()).padStart(2, '0')].join('-')) dob.setCustomValidity(`${label}'s date of birth cannot be in the future.`);
        if (!name.checkValidity() || !dob.checkValidity()) {
          event.preventDefault(); event.stopImmediatePropagation();
          (name.checkValidity() ? dob : name).reportValidity(); return;
        }
      }
    }, true);
    reindex();
  });
})();
