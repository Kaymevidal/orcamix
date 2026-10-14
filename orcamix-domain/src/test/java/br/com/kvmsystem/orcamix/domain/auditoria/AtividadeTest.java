package br.com.kvmsystem.orcamix.domain.auditoria;

import br.com.kvmsystem.orcamix.domain.fornecedor.FornecedorId;
import br.com.kvmsystem.orcamix.domain.funcionario.FuncionarioId;
import br.com.kvmsystem.orcamix.domain.usuario.UsuarioId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AtividadeTest {

    private static final Instant AGORA = Instant.parse("2026-10-14T13:00:00Z");
    private static final Autor JOAO = Autor.usuario(UsuarioId.novo(), "João");

    @Test
    void registraQuemOQueEQuando() {
        Atividade atividade = Atividade.registrar(AGORA, JOAO, TipoDeAtividade.ITEM_CADASTRADO, "  Arroz (kg)  ");

        assertThat(atividade.id()).isNotNull();
        assertThat(atividade.quando()).isEqualTo(AGORA);
        assertThat(atividade.autor()).isEqualTo(JOAO);
        assertThat(atividade.tipo()).isEqualTo(TipoDeAtividade.ITEM_CADASTRADO);
        assertThat(atividade.detalhe()).isEqualTo("Arroz (kg)");
    }

    @ParameterizedTest(name = "detalhe \"{0}\" é recusado")
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void detalheEhObrigatorio(String detalhe) {
        assertThatThrownBy(() -> Atividade.registrar(AGORA, JOAO, TipoDeAtividade.ENTRADA, detalhe))
                .isInstanceOfAny(IllegalArgumentException.class, NullPointerException.class);
    }

    @ParameterizedTest(name = "detalhe de {0} caracteres fica com {1}")
    @org.junit.jupiter.params.provider.CsvSource({
            "1,   1",
            "499, 499",
            "500, 500",
            "501, 500",
            "5000, 500",
    })
    void detalheLongoDemaisECortadoNaNovaENuncaPassaDoLimite(int tamanho, int esperado) {
        Atividade atividade = Atividade.registrar(AGORA, JOAO, TipoDeAtividade.ITEM_ALTERADO, "a".repeat(tamanho));

        assertThat(atividade.detalhe()).hasSize(esperado);
        if (tamanho > Atividade.TAMANHO_MAXIMO_DO_DETALHE) {
            assertThat(atividade.detalhe()).endsWith("…");
        }
    }

    @Test
    void corteNaoPartiCaractereEmDoisPedacos() {
        // o emoji ocupa as posições 498 e 499: cortar em 499 deixaria meio emoji
        String comEmojiNaBorda = "a".repeat(498) + "😀" + "b".repeat(10);

        Atividade atividade = Atividade.registrar(AGORA, JOAO, TipoDeAtividade.ITEM_ALTERADO, comEmojiNaBorda);

        assertThat(atividade.detalhe()).isEqualTo("a".repeat(498) + "…");
    }

    @Test
    void reconstruirComDetalheAcimaDoLimiteEhDadoCorrompido() {
        assertThatThrownBy(() -> new Atividade(AtividadeId.novo(), AGORA, JOAO, TipoDeAtividade.ENTRADA,
                "x".repeat(501))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void camposObrigatorios() {
        assertThatThrownBy(() -> Atividade.registrar(null, JOAO, TipoDeAtividade.ENTRADA, "x"))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Atividade.registrar(AGORA, null, TipoDeAtividade.ENTRADA, "x"))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Atividade.registrar(AGORA, JOAO, null, "x"))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void autorGuardaTipoIdENome() {
        FuncionarioId maria = FuncionarioId.novo();
        FornecedorId atacado = FornecedorId.novo();

        assertThat(Autor.funcionario(maria, " Maria ")).isEqualTo(new Autor(TipoDeAutor.FUNCIONARIO, maria.valor(), "Maria"));
        assertThat(Autor.fornecedor(atacado, "Atacado").tipo()).isEqualTo(TipoDeAutor.FORNECEDOR);
        assertThatThrownBy(() -> Autor.usuario(UsuarioId.novo(), " ")).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest(name = "{0} tem categoria e descrição")
    @EnumSource(TipoDeAtividade.class)
    void todoTipoTemCategoriaEDescricao(TipoDeAtividade tipo) {
        assertThat(tipo.categoria()).isNotNull();
        assertThat(tipo.descricao()).isNotBlank();
    }

    @Test
    void cadaTipoEstaEmExatamenteUmaCategoria() {
        Set<TipoDeAtividade> vistos = EnumSet.noneOf(TipoDeAtividade.class);
        for (CategoriaDeAtividade categoria : CategoriaDeAtividade.values()) {
            Set<TipoDeAtividade> daCategoria = TipoDeAtividade.da(categoria);
            assertThat(daCategoria).as(categoria.name()).isNotEmpty();
            assertThat(daCategoria.stream().filter(vistos::contains)).as(categoria.name()).isEmpty();
            vistos.addAll(daCategoria);
        }
        assertThat(vistos).containsExactlyInAnyOrder(TipoDeAtividade.values());
        assertThat(Arrays.stream(CategoriaDeAtividade.values()).map(CategoriaDeAtividade::descricao))
                .doesNotHaveDuplicates();
    }
}
