// Installed in an isolated WebKit content world, never on third-party frames.
(() => {
  const floors = () => Array.from(document.querySelectorAll('.read_t[id^="readfloor_"]'));
  const label = el => el.querySelector('.tipTop a.s2')?.textContent.trim() || '';
  let timer, moved = false;
  function report() {
    if (!moved) return;
    moved = false;
    const list = floors();
    const bottom = scrollY > 0 && scrollY + innerHeight >= document.documentElement.scrollHeight - 2;
    const el = bottom ? list.at(-1) : list.find(item => {
      const box = item.getBoundingClientRect();
      return box.bottom > 0 && box.top < innerHeight;
    });
    if (!el || el.id === 'readfloor_tpc') return;
    const pid = el.id.slice('readfloor_'.length);
    webkit.messageHandlers.reading.postMessage({pid, label: label(el) || '#' + pid});
  }
  addEventListener('scroll', () => {
    moved = true;
    clearTimeout(timer);
    timer = setTimeout(report, 350);
  }, {passive: true});
  addEventListener('pagehide', report);
  document.addEventListener('visibilitychange', () => { if (document.hidden) report(); });
  globalThis.reader = {
    count: () => floors().length,
    recordStart() { moved = true; report(); },
    resume(pid, text) {
      const list = floors();
      const exact = list.find(el => el.id === 'readfloor_' + pid);
      const target = exact || list.find(el => text && label(el) === text);
      if (target) target.scrollIntoView({block: 'start'});
      else scrollTo(0, 0);
      return !!exact;
    }
  };
})();
