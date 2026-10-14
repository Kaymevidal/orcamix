// Comportamentos da interface, sem nada inline (a CSP só aceita script do próprio site):
// o menu lateral no celular, a confirmação das ações que não se desfazem e o bloqueio do
// segundo clique enquanto o formulário envia.
(function () {
    'use strict';

    var corpo = document.body;
    var abrir = document.getElementById('abrir-menu');

    function menu(aberto) {
        corpo.classList.toggle('menu-aberto', aberto);
        if (abrir) {
            abrir.setAttribute('aria-expanded', aberto ? 'true' : 'false');
        }
        if (aberto) {
            var primeiro = document.querySelector('#menu-lateral a, #menu-lateral button');
            if (primeiro) {
                primeiro.focus();
            }
        } else if (abrir && corpo.contains(document.activeElement)
                && document.getElementById('menu-lateral').contains(document.activeElement)) {
            abrir.focus();
        }
    }

    if (abrir) {
        abrir.addEventListener('click', function () {
            menu(!corpo.classList.contains('menu-aberto'));
        });
        document.querySelectorAll('[data-fechar-menu]').forEach(function (elemento) {
            elemento.addEventListener('click', function () {
                menu(false);
            });
        });
        document.addEventListener('keydown', function (evento) {
            if (evento.key === 'Escape' && corpo.classList.contains('menu-aberto')) {
                menu(false);
            }
        });
    }

    var raiz = document.documentElement;
    document.querySelectorAll('[data-alternar-tema]').forEach(function (botao) {
        botao.setAttribute('aria-pressed', raiz.getAttribute('data-tema') === 'escuro' ? 'true' : 'false');
        botao.addEventListener('click', function () {
            var escuro = raiz.getAttribute('data-tema') !== 'escuro';
            if (escuro) {
                raiz.setAttribute('data-tema', 'escuro');
            } else {
                raiz.removeAttribute('data-tema');
            }
            botao.setAttribute('aria-pressed', escuro ? 'true' : 'false');
            try {
                window.localStorage.setItem('orcamix-tema', escuro ? 'escuro' : 'claro');
            } catch (semArmazenamento) {
                // sem localStorage o tema vale só para esta página
            }
        });
    });

    document.addEventListener('submit', function (evento) {
        var formulario = evento.target;
        var pergunta = formulario.getAttribute('data-confirmar');
        if (pergunta && !window.confirm(pergunta)) {
            evento.preventDefault();
            return;
        }
        if (formulario.hasAttribute('hx-post')) {
            return;
        }
        formulario.querySelectorAll('button[type="submit"]').forEach(function (botao) {
            botao.disabled = true;
            botao.classList.add('enviando');
        });
    });

    // voltar pelo navegador reabre a página da memória com o botão ainda travado
    window.addEventListener('pageshow', function () {
        document.querySelectorAll('button.enviando').forEach(function (botao) {
            botao.disabled = false;
            botao.classList.remove('enviando');
        });
    });
})();
