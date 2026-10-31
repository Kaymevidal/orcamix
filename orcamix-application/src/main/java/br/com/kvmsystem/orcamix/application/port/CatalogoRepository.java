package br.com.kvmsystem.orcamix.application.port;

import br.com.kvmsystem.orcamix.domain.plataforma.Catalogo;
import br.com.kvmsystem.orcamix.domain.plataforma.ContaDeFornecedorId;

import java.util.List;

/**
 * O catálogo de cada fornecedor: produtos, preços e promoções.
 *
 * <p>Lido e gravado inteiro, como contagem e cotação, e a leitura trava a
 * linha-raiz: dois envios do mesmo fornecedor se enfileiram em vez de um
 * sobrescrever o outro.
 */
public interface CatalogoRepository {

    /** Nunca vazio: fornecedor sem produto nenhum devolve {@code Catalogo.vazio()}. */
    Catalogo doFornecedor(ContaDeFornecedorId fornecedor);

    /** Os catálogos destes fornecedores, na ordem em que foram pedidos. */
    List<Catalogo> deTodos(List<ContaDeFornecedorId> fornecedores);

    void save(Catalogo catalogo);
}
