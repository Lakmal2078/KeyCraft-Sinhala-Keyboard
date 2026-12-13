// Fetch public release metadata only. The typing playground runs independently.
(() => {
  const api = 'https://api.github.com/repos/Lakmal2078/KeyCraft-Sinhala-Keyboard/releases';

  async function read(path) {
    const response = await fetch(api + path, { credentials: 'omit', referrerPolicy: 'no-referrer' });
    if (!response.ok) throw new Error('Release metadata unavailable');
    return response.json();
  }

  async function downloads() {
    let total = 0;
    for (let page = 1; ; page++) {
      const releases = await read('?per_page=100&page=' + page);
      if (!Array.isArray(releases)) throw new Error('Invalid release list');
      for (const release of releases) {
        if (release.draft) continue;
        for (const asset of release.assets) {
          if (/\.apk$/i.test(asset.name) && asset.state === 'uploaded') {
            if (!Number.isSafeInteger(asset.download_count)) throw new Error('Invalid count');
            total += asset.download_count;
          }
        }
      }
      if (releases.length < 100) return total;
    }
  }

  function show(id, value) {
    const field = document.getElementById(id);
    field.textContent = value;
    field.parentElement.hidden = false;
  }

  // Keep the permanent download links usable if GitHub rate-limits either request.
  read('/latest').then(release => {
    if (release.tag_name) show('latest-tag', release.tag_name);
  }).catch(() => {});
  downloads().then(total => show('apk-total', total.toLocaleString('en-US'))).catch(() => {});
})();
