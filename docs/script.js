const apkButtons = document.querySelectorAll('[data-download-apk]');

apkButtons.forEach((button) => {
  button.addEventListener('click', () => {
    button.dataset.clicked = 'true';
  });
});
