(() => {
  const initSessionTimer = async () => {
    const sessionCard = document.getElementById('login-session');
    const loginEl = document.getElementById('loginAtText');
    const logoutEl = document.getElementById('logoutAtText');
    const navbarTimer = document.getElementById('navbarSessionTimer');
    const profileTimer = document.getElementById('profileSessionTimer');

    const toMillis = value => {
      if (value === null || value === undefined || value === '') return 0;
      const n = Number(value);
      return Number.isFinite(n) && n > 0 ? n : 0;
    };

    // Prefer server-rendered session values. The API fallback makes the timer
    // independent of Thymeleaf fragment execution/caching on every page.
    let loginAt = toMillis(window.EMS_LOGIN_AT);
    let logoutAt = toMillis(window.EMS_LOGOUT_AT);

    if (!loginAt && sessionCard) loginAt = toMillis(sessionCard.dataset.loginAt);
    if (!logoutAt && sessionCard) logoutAt = toMillis(sessionCard.dataset.logoutAt);

    if (!loginAt || !logoutAt) {
      try {
        const response = await fetch('/profile/session-info', {
          method: 'GET',
          credentials: 'same-origin',
          cache: 'no-store',
          headers: { 'Accept': 'application/json' }
        });
        if (response.ok) {
          const data = await response.json();
          loginAt = toMillis(data.loginAt);
          logoutAt = toMillis(data.logoutAt);
          window.EMS_LOGIN_AT = loginAt || null;
          window.EMS_LOGOUT_AT = logoutAt || null;
        }
      } catch (error) {
        console.error('[EMS] Unable to load login session information.', error);
      }
    }

    const formatDateTime = millis => millis
      ? new Date(millis).toLocaleString([], { dateStyle: 'medium', timeStyle: 'medium' })
      : 'Session information unavailable';

    const render = (el, value) => {
      if (el) el.textContent = value;
    };

    render(loginEl, formatDateTime(loginAt));
    render(logoutEl, formatDateTime(logoutAt));

    const renderRemaining = () => {
      if (!logoutAt) {
        render(navbarTimer, '--:--:--');
        render(profileTimer, '--:--:--');
        return;
      }

      const ms = logoutAt - Date.now();
      if (ms <= 0) {
        render(navbarTimer, '00:00:00');
        render(profileTimer, '00:00:00');
        window.location.replace('/logout');
        return;
      }

      let seconds = Math.floor(ms / 1000);
      const hours = Math.floor(seconds / 3600);
      seconds %= 3600;
      const minutes = Math.floor(seconds / 60);
      seconds %= 60;
      const value = [hours, minutes, seconds]
        .map(v => String(v).padStart(2, '0'))
        .join(':');

      render(navbarTimer, value);
      render(profileTimer, value);
    };

    renderRemaining();
    window.setInterval(renderRemaining, 1000);
  };

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initSessionTimer, { once: true });
  } else {
    initSessionTimer();
  }
})();
