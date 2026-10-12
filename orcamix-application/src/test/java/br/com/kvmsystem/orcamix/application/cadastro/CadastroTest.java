package br.com.kvmsystem.orcamix.application.cadastro;

import br.com.kvmsystem.orcamix.application.erro.Erro;
import br.com.kvmsystem.orcamix.application.teste.Cenario;
import br.com.kvmsystem.orcamix.domain.fornecedor.Fornecedor;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorItem;
import br.com.kvmsystem.orcamix.domain.funcionario.Funcionario;
import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;
import br.com.kvmsystem.orcamix.domain.item.Item;
import br.com.kvmsystem.orcamix.domain.item.Unidade;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static br.com.kvmsystem.orcamix.application.teste.Cenario.dec;
import static br.com.kvmsystem.orcamix.application.teste.Verificacoes.falhaCom;
import static org.assertj.core.api.Assertions.assertThat;

class CadastroTest {

    private final Cenario c = new Cenario().comCatalogo();

    @ParameterizedTest(name = "\"{0}\" → {1}")
    @CsvSource(delimiter = '|', textBlock = """
            (15) 99999-8888        | +5515999998888
            15 99999 8888          | +5515999998888
            (15) 3222-1100         | +551532221100
            015 99999-8888         | +5515999998888
            5515999998888          | +5515999998888
            +55 (15) 99999-8888    | +5515999998888
            +1 415 555 2671        | +14155552671
            """)
    void telefoneDigitadoViraE164(String digitado, String esperado) {
        FornecedorId id = c.cadastroDeFornecedores.cadastrar("Fornecedor", digitado, null, null);

        assertThat(c.banco.fornecedores.findById(id).orElseThrow().telefoneWhatsapp()).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "\"{0}\" é recusado")
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "99999-8888", "123", "+55 15", "abc", "(15) 99999-88881234"})
    void telefoneInvalido(String digitado) {
        falhaCom(Erro.TELEFONE_INVALIDO, () -> c.cadastroDeFornecedores.cadastrar("Fornecedor", digitado, null, null));
    }

    @Test
    void campoInvalidoViraErroDeCadastroNaoExcecaoCrua() {
        falhaCom(Erro.DADOS_INVALIDOS,
                () -> c.cadastroDeItens.cadastrar("  ", Unidade.KG, null, null, dec("1")));
        falhaCom(Erro.DADOS_INVALIDOS,
                () -> c.cadastroDeItens.cadastrar("Arroz", Unidade.KG, null, null, dec("-1")));
        falhaCom(Erro.DADOS_INVALIDOS,
                () -> c.cadastroDeItens.alterar(c.arroz, "Arroz", null, null, dec("-1")));
        falhaCom(Erro.DADOS_INVALIDOS,
                () -> c.cadastroDeFornecedores.vincularItem(c.atacado, c.sal, null, dec("0")));
    }

    @Test
    void alteracaoInvalidaNaoGravaNadaPelaMetade() {
        falhaCom(Erro.DADOS_INVALIDOS,
                () -> c.cadastroDeItens.alterar(c.arroz, "Arroz tipo 1", null, null, dec("-1")));

        assertThat(c.banco.itens.findById(c.arroz).orElseThrow().descricao()).isEqualTo("Arroz agulhinha");
    }

    @Test
    void listaSoAtivosEmOrdemAlfabetica() {
        c.cadastroDeItens.desativar(c.oleo);
        c.cadastroDeFornecedores.desativar(c.hortifruti);

        assertThat(c.cadastroDeItens.listarAtivos()).extracting(Item::descricao)
                .containsExactly("Arroz agulhinha", "Feijão carioca", "Sal", "Tomate");
        assertThat(c.cadastroDeFornecedores.listarAtivos()).extracting(Fornecedor::nome)
                .containsExactly("Atacado Bom Preço");

        c.cadastroDeItens.reativar(c.oleo);
        assertThat(c.cadastroDeItens.listarAtivos()).hasSize(5);
    }

    @Test
    void naoVinculaItemOuFornecedorDesativado() {
        c.cadastroDeItens.desativar(c.sal);
        falhaCom(Erro.ITEM_INATIVO, () -> c.cadastroDeFornecedores.vincularItem(c.atacado, c.sal, null, dec("1")));

        c.cadastroDeFornecedores.desativar(c.hortifruti);
        falhaCom(Erro.FORNECEDOR_INATIVO,
                () -> c.cadastroDeFornecedores.vincularItem(c.hortifruti, c.arroz, null, dec("1")));
    }

    @Test
    void vincularDeNovoAtualizaAEmbalagemEDesvincularRemove() {
        c.cadastroDeFornecedores.vincularItem(c.atacado, c.arroz, "ARR1", dec("1"));

        assertThat(c.cadastroDeFornecedores.itensDoFornecedor(c.atacado))
                .filteredOn(v -> v.item().equals(c.arroz))
                .singleElement()
                .extracting(FornecedorItem::embalagemMinima, FornecedorItem::codigoNoFornecedor)
                .containsExactly(dec("1"), "ARR1");

        c.cadastroDeFornecedores.desvincularItem(c.atacado, c.arroz);
        assertThat(c.cadastroDeFornecedores.itensDoFornecedor(c.atacado)).extracting(FornecedorItem::item)
                .doesNotContain(c.arroz);
    }

    @Test
    void funcionarioComTelefoneDigitadoDoJeitoDoUsuario() {
        FuncionarioId ana = c.cadastroDeFuncionarios.cadastrar("Ana", "(15) 96666-5555");

        assertThat(c.banco.funcionarios.findById(ana).orElseThrow().telefoneWhatsapp()).isEqualTo("+5515966665555");
        falhaCom(Erro.TELEFONE_INVALIDO, () -> c.cadastroDeFuncionarios.cadastrar("Ana", "96666"));
        falhaCom(Erro.DADOS_INVALIDOS, () -> c.cadastroDeFuncionarios.cadastrar("  ", "(15) 96666-5555"));
    }

    @Test
    void funcionarioDesativadoSaiDaListaMasNaoEApagado() {
        c.cadastroDeFuncionarios.desativar(c.pedro);

        assertThat(c.cadastroDeFuncionarios.listarAtivos()).extracting(Funcionario::nome).containsExactly("Maria");
        assertThat(c.banco.funcionarios.findById(c.pedro)).isPresent();

        c.cadastroDeFuncionarios.alterar(c.pedro, "Pedro Henrique", "(15) 97777-6666");
        c.cadastroDeFuncionarios.reativar(c.pedro);
        assertThat(c.cadastroDeFuncionarios.listarAtivos()).extracting(Funcionario::nome)
                .containsExactly("Maria", "Pedro Henrique");
        falhaCom(Erro.FUNCIONARIO_NAO_ENCONTRADO, () -> c.cadastroDeFuncionarios.desativar(FuncionarioId.novo()));
    }
}
