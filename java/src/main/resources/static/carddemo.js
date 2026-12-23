'use strict';

// Typing replaces a hidden initial value, as on the terminal. The mouse button moves the cursor after the focus event.
for (const input of document.querySelectorAll('input[data-select]')) {
  let focused = false;
  input.addEventListener('focus', () => {
    focused = true;
    input.select();
  });
  input.addEventListener('mouseup', (event) => {
    if (focused) {
      event.preventDefault();
      input.select();
    }
    focused = false;
  });
  input.addEventListener('keydown', () => {
    focused = false;
  });
}

// Function keys work as on the terminal: F1 to F12, and Shift for F13 to F24.
const form = document.getElementById('screen-form');
if (form) {
  document.querySelector('[autofocus]')?.select();
  document.addEventListener('keydown', (event) => {
    const key = /^F(\d{1,2})$/.exec(event.key);
    if (!key || event.ctrlKey || event.altKey || event.metaKey || Number(key[1]) > 12) {
      return;
    }
    event.preventDefault();
    if (event.repeat) {
      return;
    }
    const aid = document.createElement('input');
    aid.type = 'hidden';
    aid.name = 'aid';
    aid.value = 'PF' + (Number(key[1]) + (event.shiftKey ? 12 : 0));
    form.append(aid);
    form.submit();
    aid.remove();
  });
}
