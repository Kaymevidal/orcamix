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

import java.util.List;

import static br.com.kvmsystem.orcamix.application.teste.Cenario.dec;
import static br.com.kvmsystem.orcamix.application.teste.Verificacoes.falhaCom;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CadastroTest {

    private final Cenario c = new Cenario().comCatalogo();

    private static ItemParaImportar importar(String nome, Unidade unidade, String consumo) {
        return new ItemParaImportar(nome, unidade, null, "Despensa", dec(consumo));
    }

    @Test
    void importaDaPlanilhaPulandoQuemJaExisteMesmoDesativadoOuRepetidoNaPlanilha() {
        c.cadastroDeItens.desativar(c.restaurante, c.sal);
        int antes = c.cadastroDeItens.listarTodos(c.restaurante).size();

        ItensImportados resultado = c.cadastroDeItens.importar(c.restaurante, List.of(
                importar("Batata", Unidade.KG, "15"),
                importar("  ARROZ AGULHINHA ", Unidade.KG, "20"),
                importar("sal", Unidade.KG, "1"),
                importar("Cebola", Unidade.KG, "8"),
                importar("batata", Unidade.CX, "2")));

        assertThat(resultado.cadastrados()).containsExactly("Batata", "Cebola");
        assertThat(resultado.repetidos()).containsExactly("ARROZ AGULHINHA", "sal", "batata");
        assertThat(c.cadastroDeItens.listarTodos(c.restaurante)).hasSize(antes + 2);
        Item batata = c.cadastroDeItens.listarAtivos(c.restaurante).stream()
                .filter(item -> item.descricao().equals("Batata")).findFirst().orElseThrow();
        assertThat(batata.localEstoque()).isEqualTo("Despensa");
        assertThat(batata.consumoSemanal()).isEqualByComparingTo("15");
        assertThat(c.atividadesEmOrdem(c.restaurante).getLast().detalhe()).isEqualTo("2 itens: Batata, Cebola");
    }

    @Test
    void importacaoETudoOuNada() {
        int antes = c.cadastroDeItens.listarTodos(c.restaurante).size();

        falhaCom(Erro.DADOS_INVALIDOS, () -> c.cadastroDeItens.importar(c.restaurante, List.of(
                importar("Batata", Unidade.KG, "15"),
                importar("Cebola", Unidade.KG, "-1"))));
        falhaCom(Erro.DADOS_INVALIDOS, () -> c.cadastroDeItens.importar(c.restaurante, List.of(
                new ItemParaImportar("Alho", null, null, null, dec("1")))));
        falhaCom(Erro.DADOS_INVALIDOS, () -> c.cadastroDeItens.importar(c.restaurante, List.of()));

        assertThat(c.cadastroDeItens.listarTodos(c.restaurante)).hasSize(antes);
    }

    @Test
    void importacaoNaoEnxergaOsItensDeOutroRestaurante() {
        var ana = c.outroRestaurante();

        ItensImportados resultado = c.cadastroDeItens.importar(ana, List.of(importar("Arroz agulhinha", Unidade.KG, "5")));

        assertThat(resultado.cadastrados()).containsExactly("Arroz agulhinha");
        assertThat(c.cadastroDeItens.listarTodos(ana)).hasSize(1);
    }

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
        FornecedorId id = c.cadastroDeFornecedores.cadastrar(c.restaurante, "Fornecedor", digitado, null, null);

        assertThat(c.banco.fornecedores.findById(c.restaurante, id).orElseThrow().telefoneWhatsapp()).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "\"{0}\" é recusado")
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "99999-8888", "123", "+55 15", "abc", "(15) 99999-88881234"})
    void telefoneInvalido(String digitado) {
        falhaCom(Erro.TELEFONE_INVALIDO, () -> c.cadastroDeFornecedores.cadastrar(c.restaurante, "Fornecedor", digitado, null, null));
    }

    @Test
    void erroDeTelefoneNaoLevaONumeroParaOLog() {
        assertThatThrownBy(() -> c.cadastroDeFornecedores.cadastrar(c.restaurante, "Fornecedor", "(15) 99999-88881234", null, null))
                .hasMessageNotContaining("99999")
                .hasMessageContaining("15 dígitos");
    }

    @Test
    void campoInvalidoViraErroDeCadastroNaoExcecaoCrua() {
        falhaCom(Erro.DADOS_INVALIDOS,
                () -> c.cadastroDeItens.cadastrar(c.restaurante, "  ", Unidade.KG, null, null, dec("1")));
        falhaCom(Erro.DADOS_INVALIDOS,
                () -> c.cadastroDeItens.cadastrar(c.restaurante, "Arroz", Unidade.KG, null, null, dec("-1")));
        falhaCom(Erro.DADOS_INVALIDOS,
                () -> c.cadastroDeItens.alterar(c.restaurante, c.arroz, "Arroz", null, null, dec("-1")));
        falhaCom(Erro.DADOS_INVALIDOS,
                () -> c.cadastroDeFornecedores.vincularItem(c.restaurante, c.atacado, c.sal, null, dec("0")));
    }

    @Test
    void alteracaoInvalidaNaoGravaNadaPelaMetade() {
        falhaCom(Erro.DADOS_INVALIDOS,
                () -> c.cadastroDeItens.alterar(c.restaurante, c.arroz, "Arroz tipo 1", null, null, dec("-1")));

        assertThat(c.banco.itens.findById(c.restaurante, c.arroz).orElseThrow().descricao()).isEqualTo("Arroz agulhinha");
    }

    @Test
    void listaSoAtivosEmOrdemAlfabetica() {
        c.cadastroDeItens.desativar(c.restaurante, c.oleo);
        c.cadastroDeFornecedores.desativar(c.restaurante, c.hortifruti);

        assertThat(c.cadastroDeItens.listarAtivos(c.restaurante)).extracting(Item::descricao)
                .containsExactly("Arroz agulhinha", "Feijão carioca", "Sal", "Tomate");
        assertThat(c.cadastroDeFornecedores.listarAtivos(c.restaurante)).extracting(Fornecedor::nome)
                .containsExactly("Atacado Bom Preço");

        c.cadastroDeItens.reativar(c.restaurante, c.oleo);
        assertThat(c.cadastroDeItens.listarAtivos(c.restaurante)).hasSize(5);
    }

    @Test
    void naoVinculaItemOuFornecedorDesativado() {
        c.cadastroDeItens.desativar(c.restaurante, c.sal);
        falhaCom(Erro.ITEM_INATIVO, () -> c.cadastroDeFornecedores.vincularItem(c.restaurante, c.atacado, c.sal, null, dec("1")));

        c.cadastroDeFornecedores.desativar(c.restaurante, c.hortifruti);
        falhaCom(Erro.FORNECEDOR_INATIVO,
                () -> c.cadastroDeFornecedores.vincularItem(c.restaurante, c.hortifruti, c.arroz, null, dec("1")));
    }

    @Test
    void vincularDeNovoAtualizaAEmbalagemEDesvincularRemove() {
        c.cadastroDeFornecedores.vincularItem(c.restaurante, c.atacado, c.arroz, "ARR1", dec("1"));

        assertThat(c.cadastroDeFornecedores.itensDoFornecedor(c.restaurante, c.atacado))
                .filteredOn(v -> v.item().equals(c.arroz))
                .singleElement()
                .extracting(FornecedorItem::embalagemMinima, FornecedorItem::codigoNoFornecedor)
                .containsExactly(dec("1"), "ARR1");

        c.cadastroDeFornecedores.desvincularItem(c.restaurante, c.atacado, c.arroz);
        assertThat(c.cadastroDeFornecedores.itensDoFornecedor(c.restaurante, c.atacado)).extracting(FornecedorItem::item)
                .doesNotContain(c.arroz);
    }

    @Test
    void funcionarioComTelefoneDigitadoDoJeitoDoUsuario() {
        FuncionarioId ana = c.cadastroDeFuncionarios.cadastrar(c.restaurante, "Ana", "(15) 96666-5555");

        assertThat(c.banco.funcionarios.findById(c.restaurante, ana).orElseThrow().telefoneWhatsapp()).isEqualTo("+5515966665555");
        falhaCom(Erro.TELEFONE_INVALIDO, () -> c.cadastroDeFuncionarios.cadastrar(c.restaurante, "Ana", "96666"));
        falhaCom(Erro.DADOS_INVALIDOS, () -> c.cadastroDeFuncionarios.cadastrar(c.restaurante, "  ", "(15) 96666-5555"));
    }

    @Test
    void funcionarioDesativadoSaiDaListaMasNaoEApagado() {
        c.cadastroDeFuncionarios.desativar(c.restaurante, c.pedro);

        assertThat(c.cadastroDeFuncionarios.listarAtivos(c.restaurante)).extracting(Funcionario::nome).containsExactly("Maria");
        assertThat(c.banco.funcionarios.findById(c.restaurante, c.pedro)).isPresent();

        c.cadastroDeFuncionarios.alterar(c.restaurante, c.pedro, "Pedro Henrique", "(15) 97777-6666");
        c.cadastroDeFuncionarios.reativar(c.restaurante, c.pedro);
        assertThat(c.cadastroDeFuncionarios.listarAtivos(c.restaurante)).extracting(Funcionario::nome)
                .containsExactly("Maria", "Pedro Henrique");
        falhaCom(Erro.FUNCIONARIO_NAO_ENCONTRADO, () -> c.cadastroDeFuncionarios.desativar(c.restaurante, FuncionarioId.novo()));
    }

    @Test
    void listarTodosTrazOsDesativadosEListarAtivosNao() {
        c.cadastroDeItens.desativar(c.restaurante, c.sal);
        c.cadastroDeFornecedores.desativar(c.restaurante, c.hortifruti);
        c.cadastroDeFuncionarios.desativar(c.restaurante, c.pedro);

        assertThat(c.cadastroDeItens.listarAtivos(c.restaurante)).extracting(item -> item.id()).doesNotContain(c.sal);
        assertThat(c.cadastroDeItens.listarTodos(c.restaurante)).extracting(item -> item.id()).contains(c.sal);
        assertThat(c.cadastroDeFornecedores.listarTodos(c.restaurante)).extracting(f -> f.id()).contains(c.hortifruti);
        assertThat(c.cadastroDeFornecedores.listarAtivos(c.restaurante)).extracting(f -> f.id())
                .doesNotContain(c.hortifruti);
        assertThat(c.cadastroDeFuncionarios.listarTodos(c.restaurante)).extracting(f -> f.id()).contains(c.pedro);
        assertThat(c.cadastroDeFuncionarios.listarAtivos(c.restaurante)).extracting(f -> f.id())
                .doesNotContain(c.pedro);
    }
}
