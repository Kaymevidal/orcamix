// Aplica o tema escolhido antes de a página aparecer (carregado no <head>, sem defer), para não
// piscar o claro antes do escuro. A escolha fica só neste navegador; o padrão é o claro.
(function () {
    'use strict';
    try {
        if (window.localStorage.getItem('orcamix-tema') === 'escuro') {
            document.documentElement.setAttribute('data-tema', 'escuro');
        }
    } catch (semArmazenamento) {
        // navegador sem localStorage (modo privado antigo): fica o tema claro
    }
})();
