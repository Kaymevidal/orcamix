// Manda o token CSRF nas requisições do htmx. O token vem da <meta name="csrf-token"> da página.
document.addEventListener('htmx:configRequest', function (evento) {
    var meta = document.querySelector('meta[name="csrf-token"]');
    if (meta && meta.content) {
        evento.detail.headers['X-CSRF-TOKEN'] = meta.content;
    }
});
