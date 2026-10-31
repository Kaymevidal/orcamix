package br.com.kvmsystem.orcamix.application.plataforma;

import br.com.kvmsystem.orcamix.application.port.CatalogoRepository;
import br.com.kvmsystem.orcamix.application.port.ContaDeFornecedorRepository;
import br.com.kvmsystem.orcamix.application.port.SessaoDoFornecedor;
import br.com.kvmsystem.orcamix.domain.Cidade;
import br.com.kvmsystem.orcamix.domain.plataforma.Catalogo;
import br.com.kvmsystem.orcamix.domain.plataforma.ContaDeFornecedor;
import br.com.kvmsystem.orcamix.domain.plataforma.ContaDeFornecedorId;
import br.com.kvmsystem.orcamix.domain.plataforma.ItemDeCatalogo;
import br.com.kvmsystem.orcamix.domain.plataforma.Promocao;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Contas de fornecedor e catálogos em memória, para os testes dos casos de uso
 * da plataforma.
 *
 * <p>Guarda <strong>cópias</strong>, como o {@code BancoEmMemoria}: esquecer o
 * {@code save()} faz o teste falhar em vez de passar por acidente, e é isso que
 * prova que a planilha recusada não deixou meia atualização para trás.
 */
public final class PlataformaEmMemoria {

    public final Contas contas = new Contas();
    public final Catalogos catalogos = new Catalogos();
    public final Sessao sessao = new Sessao();

    public static final class Sessao implements SessaoDoFornecedor {

        private ContaDeFornecedorId atual;

        public void logar(ContaDeFornecedorId fornecedor) {
            this.atual = fornecedor;
        }

        @Override
        public ContaDeFornecedorId fornecedorLogado() {
            if (atual == null) {
                throw new IllegalStateException("nenhum fornecedor logado no teste");
            }
            return atual;
        }
    }

    public static final class Contas implements ContaDeFornecedorRepository {

        private final Map<ContaDeFornecedorId, ContaDeFornecedor> dados = new LinkedHashMap<>();

        @Override
        public Optional<ContaDeFornecedor> findById(ContaDeFornecedorId id) {
            return Optional.ofNullable(dados.get(id)).map(Contas::copia);
        }

        @Override
        public Optional<ContaDeFornecedor> findByEmail(String email) {
            return dados.values().stream()
                    .filter(conta -> conta.email().equalsIgnoreCase(email))
                    .findFirst()
                    .map(Contas::copia);
        }

        @Override
        public Optional<ContaDeFornecedor> findByCnpj(String cnpj) {
            return dados.values().stream()
                    .filter(conta -> conta.cnpj().equals(cnpj))
                    .findFirst()
                    .map(Contas::copia);
        }

        @Override
        public List<ContaDeFornecedor> findAtivosQueAtendem(Cidade cidade) {
            return dados.values().stream()
                    .filter(ContaDeFornecedor::ativo)
                    .filter(conta -> conta.atende(cidade))
                    .map(Contas::copia)
                    .toList();
        }

        @Override
        public List<ContaDeFornecedor> findAll() {
            return dados.values().stream().map(Contas::copia).toList();
        }

        @Override
        public void save(ContaDeFornecedor conta) {
            dados.put(conta.id(), copia(conta));
        }

        private static ContaDeFornecedor copia(ContaDeFornecedor conta) {
            return new ContaDeFornecedor(conta.id(), conta.cnpj(), conta.razaoSocial(), conta.nomeFantasia(),
                    conta.email(), conta.telefoneWhatsapp(), conta.area(), conta.ativo());
        }
    }

    public static final class Catalogos implements CatalogoRepository {

        private final Map<ContaDeFornecedorId, Catalogo> dados = new LinkedHashMap<>();

        @Override
        public Catalogo doFornecedor(ContaDeFornecedorId fornecedor) {
            Catalogo guardado = dados.get(fornecedor);
            return guardado == null ? Catalogo.vazio(fornecedor) : copia(guardado);
        }

        @Override
        public List<Catalogo> deTodos(List<ContaDeFornecedorId> fornecedores) {
            return fornecedores.stream().map(this::doFornecedor).toList();
        }

        @Override
        public void save(Catalogo catalogo) {
            dados.put(catalogo.fornecedor(), copia(catalogo));
        }

        private static Catalogo copia(Catalogo catalogo) {
            List<ItemDeCatalogo> itens = catalogo.itens().stream()
                    .map(item -> new ItemDeCatalogo(item.produto(), item.unidade(), item.preco(), item.marca(),
                            item.publicadoEm(), item.disponivel()))
                    .toList();
            List<Promocao> promocoes = catalogo.promocoes().stream()
                    .map(promocao -> new Promocao(promocao.produto(), promocao.preco(), promocao.inicio(),
                            promocao.fim(), promocao.quantidadeMinima(), promocao.observacao(),
                            promocao.encerrada()))
                    .toList();
            return new Catalogo(catalogo.fornecedor(), itens, promocoes);
        }
    }
}
