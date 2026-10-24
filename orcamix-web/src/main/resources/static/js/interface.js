// Comportamentos da interface, sem nada inline (a CSP só aceita script do próprio site):
// o menu lateral no celular, a confirmação das ações que não se desfazem, o bloqueio do
// segundo clique enquanto o formulário envia e os avisos para quem usa leitor de tela.
(function () {
    'use strict';

    var corpo = document.body;
    var abrir = document.getElementById('abrir-menu');
    var menuLateral = document.getElementById('menu-lateral');
    var area = document.querySelector('.area');
    var celular = window.matchMedia('(max-width: 1023px)');

    function menu(aberto) {
        var estavaAberto = corpo.classList.contains('menu-aberto');
        corpo.classList.toggle('menu-aberto', aberto);
        // no celular o menu cobre a página: o que está atrás não recebe foco nem leitura enquanto ele está aberto
        if (area) {
            if (aberto && celular.matches) {
                area.setAttribute('inert', '');
            } else {
                area.removeAttribute('inert');
            }
        }
        if (abrir) {
            abrir.setAttribute('aria-expanded', aberto ? 'true' : 'false');
        }
        if (aberto) {
            var primeiro = document.querySelector('#menu-lateral a, #menu-lateral button');
            if (primeiro) {
                primeiro.focus();
            }
        } else if (abrir && estavaAberto) {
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
        // girar o celular ou alargar a janela com o menu aberto devolve a página
        celular.addEventListener('change', function () {
            if (!celular.matches && area) {
                area.removeAttribute('inert');
            }
        });
    }

    // o botão diz a ação ("Tema escuro" / "Tema claro"), então o estado não vai também em aria-pressed
    var raiz = document.documentElement;
    document.querySelectorAll('[data-alternar-tema]').forEach(function (botao) {
        botao.addEventListener('click', function () {
            var escuro = raiz.getAttribute('data-tema') !== 'escuro';
            if (escuro) {
                raiz.setAttribute('data-tema', 'escuro');
            } else {
                raiz.removeAttribute('data-tema');
            }
            try {
                window.localStorage.setItem('orcamix-tema', escuro ? 'escuro' : 'claro');
            } catch (semArmazenamento) {
                // sem localStorage o tema vale só para esta página
            }
        });
    });

    // depois de recarregar a página com um erro ou aviso, o foco vai para ele e o leitor o lê
    var aviso = document.querySelector('[data-foco-aviso]');
    if (aviso) {
        aviso.focus();
    }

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
        // aria-disabled em vez de disabled: o botão não perde o foco do teclado enquanto envia
        formulario.querySelectorAll('button[type="submit"]').forEach(function (botao) {
            botao.setAttribute('aria-disabled', 'true');
            botao.classList.add('enviando');
        });
    });

    // enquanto envia, o segundo clique (ou Enter) não faz nada
    document.addEventListener('click', function (evento) {
        var botao = evento.target.closest ? evento.target.closest('button.enviando') : null;
        if (botao) {
            evento.preventDefault();
        }
    });

    // voltar pelo navegador reabre a página da memória com o botão ainda travado
    window.addEventListener('pageshow', function () {
        document.querySelectorAll('button.enviando').forEach(function (botao) {
            botao.removeAttribute('aria-disabled');
            botao.classList.remove('enviando');
        });
    });

    // o htmx troca pedaços da página sem recarregar: o leitor de tela é avisado do que mudou.
    // O foco volta sozinho ao controle de mesmo id (o htmx faz isso), por isso os botões têm id.
    var anuncio = document.getElementById('anuncio');
    document.addEventListener('htmx:afterSettle', function (evento) {
        var origem = evento.detail && evento.detail.elt;
        var texto = origem && origem.getAttribute ? origem.getAttribute('data-anuncio') : null;
        if (anuncio && texto) {
            anuncio.textContent = '';
            window.setTimeout(function () {
                anuncio.textContent = texto;
            }, 50);
        }
    });

    // em cartões (celular), a tabela perde a semântica pelo CSS: devolve-se pelos papéis ARIA
    document.querySelectorAll('table.empilhar').forEach(function (tabela) {
        tabela.setAttribute('role', 'table');
        tabela.querySelectorAll('thead, tbody, tfoot').forEach(function (grupo) {
            grupo.setAttribute('role', 'rowgroup');
        });
        tabela.querySelectorAll('tr').forEach(function (linha) {
            linha.setAttribute('role', 'row');
        });
        tabela.querySelectorAll('th').forEach(function (celula) {
            celula.setAttribute('role', celula.closest('tbody, tfoot') ? 'rowheader' : 'columnheader');
        });
        tabela.querySelectorAll('td').forEach(function (celula) {
            celula.setAttribute('role', 'cell');
        });
    });
})();
