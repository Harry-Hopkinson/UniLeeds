document.querySelectorAll('.lesson[aria-controls]').forEach((button) => {
  button.addEventListener('click', () => {
    document.getElementById(button.getAttribute('aria-controls')).showModal();
  });
});

