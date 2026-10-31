const RELEASE_API = 'https://api.github.com/repos/Pausiar/realtime-translate/releases/latest';

const formatSize = (bytes) => {
  const megabytes = bytes / (1024 * 1024);
  return `${megabytes >= 10 ? megabytes.toFixed(0) : megabytes.toFixed(1)} MB`;
};

const readDigest = async (release) => {
  const apk = release.assets.find((asset) => asset.name === 'realtime-translate-latest.apk');
  if (apk && typeof apk.digest === 'string' && apk.digest.startsWith('sha256:')) {
    return apk.digest.slice('sha256:'.length);
  }
  const checksum = release.assets.find((asset) => asset.name.endsWith('.sha256'));
  if (!checksum) return '';
  try {
    const response = await fetch(checksum.browser_download_url);
    if (!response.ok) return '';
    const text = await response.text();
    const match = text.match(/[a-f0-9]{64}/i);
    return match ? match[0].toLowerCase() : '';
  } catch {
    return '';
  }
};

const fillRelease = async () => {
  const versionNodes = document.querySelectorAll('[data-release-version]');
  const sizeNodes = document.querySelectorAll('[data-release-size]');
  const shaNodes = document.querySelectorAll('[data-release-sha]');
  const downloadLinks = document.querySelectorAll('[data-download]');
  const releaseBox = document.querySelector('[data-release]');

  const showRow = (name) => {
    const row = document.querySelector(`[data-release-row="${name}"]`);
    if (row) row.hidden = false;
  };

  try {
    const response = await fetch(RELEASE_API, {
      headers: { Accept: 'application/vnd.github+json' },
    });
    if (response.ok) {
      const release = await response.json();
      const tag = String(release.tag_name || '').replace(/^v/, '');
      const apkAssets = release.assets.filter((asset) => asset.name.endsWith('.apk'));
      const latest = apkAssets.find((asset) => asset.name === 'realtime-translate-latest.apk');
      const fallback = apkAssets.find((asset) => asset.name !== 'realtime-translate-latest.apk');
      const apk = latest || fallback;

      if (tag) {
        versionNodes.forEach((node) => { node.textContent = tag; });
        showRow('version');
      }
      if (apk) {
        sizeNodes.forEach((node) => { node.textContent = formatSize(apk.size); });
        downloadLinks.forEach((link) => { link.href = apk.browser_download_url; });
        showRow('size');
      }

      const digest = await readDigest(release);
      if (digest) {
        shaNodes.forEach((node) => { node.textContent = digest; });
        showRow('sha');
      }
    }
  } catch {
    // The release page in the static copy remains the source of truth.
  }

  if (releaseBox && releaseBox.querySelector('[data-release-row]:not([hidden])')) {
    releaseBox.hidden = false;
  }
};

fillRelease();
