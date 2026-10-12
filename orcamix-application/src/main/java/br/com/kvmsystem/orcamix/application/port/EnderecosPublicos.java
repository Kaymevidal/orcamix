package br.com.kvmsystem.orcamix.application.port;

import java.net.URI;

/** Os endereços das páginas abertas por link, sem login. Quem sabe o domínio do site é a camada web. */
public interface EnderecosPublicos {

    /** A página onde o fornecedor preenche preço e disponibilidade. */
    URI paginaDeCotacao(String token);

    /** A página onde o funcionário lança a contagem da lista dele. */
    URI paginaDeContagem(String token);
}
